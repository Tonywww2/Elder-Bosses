#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;

out vec2 tile;
out vec2 patchCoord;
out float opacity;
flat out float mode;
flat out float frame;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    tile = UV0;
    patchCoord = Color.rg * 2.0 - 1.0;
    mode = floor(Color.b * 255.0 + 0.5);
    opacity = Color.a;
    // Eighty repeating 100-frame cycles per Minecraft day. No per-draw uniforms.
    frame = mod(floor(GameTime * 8000.0), 100.0);
}
