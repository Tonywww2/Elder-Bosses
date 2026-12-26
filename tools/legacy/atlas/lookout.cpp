// Software voxel camera for lookout.py. No assets or OS window system required here.
#include <algorithm>
#include <array>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <thread>
#include <vector>
#ifdef _WIN32
#include <fcntl.h>
#include <io.h>
#endif

using std::max;
using std::min;
struct Vec {
    float x,y,z;
    float operator[](int i) const { return i==0 ? x : i==1 ? y : z; }
    float& operator[](int i) { return i==0 ? x : i==1 ? y : z; }
    Vec operator+(Vec b) const { return {x+b.x,y+b.y,z+b.z}; }
    Vec operator-(Vec b) const { return {x-b.x,y-b.y,z-b.z}; }
    Vec operator*(Vec b) const { return {x*b.x,y*b.y,z*b.z}; }
    Vec operator*(float s) const { return {x*s,y*s,z*s}; }
    float dot(Vec b) const { return x*b.x+y*b.y+z*b.z; }
    Vec cross(Vec b) const { return {y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x}; }
    Vec normalized() const { return *this*(1.f/std::sqrt(dot(*this))); }
};
Vec mix(Vec a,Vec b,float alpha) { return a+(b-a)*alpha; }
float clamp(float value) { return min(1.f,max(0.f,value)); }
float sq(float x) { return x*x; }

struct Settings {
    int width,height,samples,side,nStates,nBoxes,nTextures;
    float fov,farClip,fog,warm;
    Vec eye,look,sun;
};
struct State {
    int first,count,luminance,flags;
    bool opaque() const { return (flags&1)!=0; }
    bool glass() const { return (flags&2)!=0; }
};
struct Face {
    int texture,u,v;
    float us,uo,vs,vo;
};
struct Box { Vec lo,hi; Face faces[6]; };
struct Pixel { unsigned char r,g,b,a; };
struct Texture { Pixel pixels[16*16]; };
static_assert(sizeof(Settings)==80 && sizeof(Box)==192 && sizeof(Texture)==1024);
template<class T> void read(T *out,size_t n) {
    if (fread(out,sizeof(T),n,stdin)!=n) { fprintf(stderr,"Truncated camera input\n"); std::exit(2); }
}

Settings cfg;
std::vector<State> states;
std::vector<Box> boxes;
std::vector<Texture> textures;
std::vector<uint16_t> cells;
std::vector<unsigned char> sky,glow;
float srgb[256];
int strides[3];

int cell(int x,int y,int z) { return x + cfg.side*(z+cfg.side*y); }
bool within(int x,int y,int z) {
    return min(min(x,y),z)>=0 && max(max(x,y),z)<cfg.side;
}

// Seed skylight from the exposed columns. Propagate both sky and block light
// through openings. Only starting voxels bordering a darker cell enter the sky queue.
void illumination() {
    const int n=cfg.side;
    sky.resize(cells.size());
    glow.resize(cells.size());
    std::vector<int> lamps, edges;
    for (int z=0;z<n;z++) for (int x=0;x<n;x++) {
        int light=15;
        for(int y=n-1;y>=0;y--) {
            int i=cell(x,y,z);
            const State& state=states[cells[i]];
            if(state.luminance) {
                glow[i]=state.luminance;
                lamps.push_back(i);
            }
            if(state.opaque()) light=0;
            sky[i]=light;
        }
    }
    for (int y=1;y<n-1;y++) for (int z=1;z<n-1;z++) {
        for (int i=cell(1,y,z),end=i+n-2;i<end;i++) {
            if (sky[i] && !(sky[i-1] && sky[i+1] && sky[i+n] && sky[i-n])) edges.push_back(i);
        }
    }
    auto spread=[&](std::vector<int>& queue,std::vector<unsigned char>& values) {
        for(size_t k=0;k<queue.size();k++) {
            int i=queue[k];
            int l=values[i]-1;
            if (!l || i<n*n || i>=(n-1)*n*n || i%n==0 || i%n==n-1 || i/n%n==0 || i/n%n==n-1) continue;
            for(int step:strides) for(int j:{i-step,i+step}) {
                if(l<=values[j] || states[cells[j]].opaque()) continue;
                values[j]=l;
                queue.push_back(j);
            }
        }
    };
    spread(lamps,glow);
    spread(edges,sky);
}

Vec skyColor(Vec ray) {
    Vec horizon=mix({.68f,.87f,.94f},{1.23f,.87f,.55f},cfg.warm);
    Vec high=mix({.073f,.25f,.47f},{.17f,.32f,.55f},cfg.warm);
    Vec low=mix({.044f,.121f,.154f},{.36f,.22f,.13f},cfg.warm);
    Vec color=ray.y>=0 ? mix(horizon,high,clamp(std::sqrt(ray.y*1.44f))) :
                            mix(horizon,low,clamp(std::sqrt(-ray.y*1.9f)));
    float bright=std::pow(max(0.f,cfg.sun.dot(ray)),12.f);
    // Veils of distant mist break up long sightlines over the ring's void.
    float veil=.5f+.5f*std::sin(ray.x*12.f+ray.z*8.f+ray.y*24.f);
    color=color*(.89f+.11f*veil);
    return color+Vec{.88f,.64f,.29f}*bright;
}

struct Hit {
    int id,axis,sign;
    float distance;
    Pixel pixel;
};

// Front-most surface of every box in the current cell, including stair risers.
// Derive UV from the resolved face affine map, never from a camera projection.
bool findFace(Vec eye,Vec inv,int x,int y,int z,const State& state,float far,Hit& hit) {
    Vec local=eye-Vec{float(x),float(y),float(z)};
    float best=far+.0001f;
    bool found=false;
    for (int j=state.first;j<state.first+state.count;j++) {
        const Box &box=boxes[j];
        Vec lo=(box.lo-local)*inv, hi=(box.hi-local)*inv;
        float a=min(lo.x,hi.x), b=min(lo.y,hi.y), c=min(lo.z,hi.z);
        float enter=max(max(a,b),c);
        if(enter<0 || enter>=best || enter>min(min(max(lo.x,hi.x),max(lo.y,hi.y)),max(lo.z,hi.z))) continue;
        int axis=enter==a ? 0 : enter==b ? 1 : 2;
        int sign=inv[axis]<0 ? 1 : -1;
        const Face& face=box.faces[axis*2+(sign>0)];
        if(face.texture<0) continue;
        float u=(local[face.u]+enter/inv[face.u])*face.us+face.uo;
        float v=(local[face.v]+enter/inv[face.v])*face.vs+face.vo;
        auto pixel=textures[face.texture].pixels[std::clamp(int(v),0,15)*16+std::clamp(int(u),0,15)];
        if(pixel.a<42 && !state.glass()) continue;
        best=enter;
        hit.axis=axis;
        hit.sign=sign;
        hit.distance=enter;
        hit.pixel=pixel;
        found=true;
    }
    return found;
}

bool trace(Vec origin,Vec ray,float far,Hit& hit,bool shadow=false) {
    auto reciprocal=[](float f){ return std::abs(f)<1e-8f ? 1e8f : 1.f/f; };
    Vec inv={reciprocal(ray.x),reciprocal(ray.y),reciprocal(ray.z)};
    int coord[3],step[3];
    Vec next,interval;
    for (int i=0;i<3;i++) {
        coord[i]=int(std::floor(origin[i]));
        step[i]=inv[i]<0 ? -1 : 1;
        interval[i]=std::abs(inv[i]);
        next[i]=(coord[i]+(step[i]>0)-origin[i])*inv[i];
    }
    int index=cell(coord[0],coord[1],coord[2]);
    while(within(coord[0],coord[1],coord[2])) {
        int axis=next.x<next.y ? (next.x<next.z ? 0 : 2) : (next.y<next.z ? 1 : 2);
        int id=cells[index];
        if (id) {
            const State &s=states[id];
            if (shadow && s.opaque()) return true;
            if ((!shadow || !s.glass()) &&
                findFace(origin,inv,coord[0],coord[1],coord[2],s,min(far,next[axis]),hit)) {
                hit.id=index;
                return true;
            }
        }
        if(next[axis]>=far) return false;
        next[axis]+=interval[axis];
        coord[axis]+=step[axis];
        index+=step[axis]*strides[axis];
    }
    return false;
}

float occlusion(Vec pos,int axis,int index) {
    int a=(axis+1)%3,b=(axis+2)%3;
    float u=pos[a]-std::floor(pos[a])-.5f,v=pos[b]-std::floor(pos[b])-.5f;
    auto blocked=[](int i){ return i>=0 && i<int(cells.size()) && states[cells[i]].opaque(); };
    int du=strides[a]*(u<0?-1:1),dv=strides[b]*(v<0?-1:1);
    float s=blocked(index+du)*sq(u),t=blocked(index+dv)*sq(v);
    float corner=blocked(index+du+dv)*sq(2*u*v);
    return 1.f-min(.60f,1.32f*(s+t+.72f*corner));
}

Vec radiance(Vec eye,Vec ray,Vec sun,int passes=0) {
    Hit hit;
    if(!trace(eye,ray,cfg.farClip,hit)) return skyColor(ray);
    Vec normal{};
    normal[hit.axis]=float(hit.sign);
    Vec pos=eye+ray*hit.distance;
    Vec start=pos+normal*.002f;
    const State &state=states[cells[hit.id]];
    auto p=hit.pixel;
    Vec albedo={srgb[p.r],srgb[p.g],srgb[p.b]};
    if (state.glass() && passes<3) {
        Vec behind=radiance(pos+ray*.003f,ray,sun,passes+1);
        float opacity=.13f+.40f*(p.a/255.f);
        return mix(behind,albedo+skyColor(ray)*.14f,opacity);
    }
    int i=cell(int(start.x),int(start.y),int(start.z));
    if(i<0 || i>=int(sky.size())) i=hit.id;
    float skylight=sky[i]/15.f;
    float artificial=glow[i]/15.f;
    float ao=occlusion(pos,hit.axis,i);
    float cosine=normal.dot(sun);
    Hit obstacle;
    bool sunny=cosine>0 && !trace(start,sun,min(148.f,cfg.farClip),obstacle,true);
    Vec ambient=mix({.26f,.34f,.44f},{.31f,.31f,.38f},cfg.warm);
    Vec direct=mix({1.13f,.96f,.64f},{1.29f,.94f,.57f},cfg.warm);
    Vec light=ambient*((.48f+skylight*.97f)*(.84f+.19f*normal.y)*ao);
    light=light+Vec{1.58f,.73f,.25f}*(sq(artificial)*ao);
    if(sunny) light=light+direct*(cosine*(.78f+.22f*ao));
    Vec color=albedo*light;
    if(state.luminance) {
        float intensity=state.luminance/15.f;
        color=color+albedo*(2.8f*intensity);
    }
    if ((state.flags&4) && normal.y>0) {
        color=mix(color,Vec{.087f,.20f,.20f},.52f);
        color=mix(color,skyColor(ray),.14f+.29f*std::pow(1+ray.y,6.f));
    }
    float tau=cfg.fog*hit.distance;
    float fog=1.f-std::exp(-tau*(.41f+tau*.54f));
    return mix(color,skyColor(ray),fog);
}

int main() {
#ifdef _WIN32
    _setmode(_fileno(stdin),_O_BINARY);
    _setmode(_fileno(stdout),_O_BINARY);
#endif
    read(&cfg,1);
    strides[0]=1; strides[1]=cfg.side*cfg.side; strides[2]=cfg.side;
    states.resize(cfg.nStates); boxes.resize(cfg.nBoxes); textures.resize(cfg.nTextures);
    cells.resize(cfg.side*cfg.side*cfg.side);
    read(states.data(),states.size()); read(boxes.data(),boxes.size());
    read(textures.data(),textures.size()); read(cells.data(),cells.size());
    for(int i=0;i<256;i++) srgb[i]=std::pow(i/255.f,2.1f);
    illumination();
    Vec forward=(cfg.look-cfg.eye).normalized();
    Vec right=Vec{0,1,0}.cross(forward).normalized()*-1.f;
    Vec up=right.cross(forward).normalized();
    float focal=cfg.width/(2*std::tan(cfg.fov*3.14159265f/360.f));
    cfg.sun=cfg.sun.normalized();
    std::vector<Vec> image(cfg.width*cfg.height);
    std::atomic<int> row=0;
    auto render=[&]() {
        int y;
        while((y=row.fetch_add(1))<cfg.height) for(int x=0;x<cfg.width;x++) {
            Vec sum{};
            int n=cfg.samples;
            for(int v=0;v<n;v++) for(int u=0;u<n;u++) {
                float dx=(u+.5f)/n,dy=(v+.5f)/n;
                Vec dir=forward*focal+right*(x+dx-.5f*cfg.width)+up*(.5f*cfg.height-y-dy);
                Vec sun=(cfg.sun+Vec{dy-.5f,0,dx-.5f}*.025f).normalized();
                sum=sum+radiance(cfg.eye,dir.normalized(),sun);
            }
            image[y*cfg.width+x]=sum*(1.f/(n*n));
        }
    };
    std::vector<std::thread> pool;
    for(unsigned j=0;j<std::clamp(std::thread::hardware_concurrency(),1u,10u);j++) pool.emplace_back(render);
    for(auto &worker:pool) worker.join();
    return fwrite(image.data(),sizeof(Vec),image.size(),stdout)==image.size() ? 0 : 1;
}
