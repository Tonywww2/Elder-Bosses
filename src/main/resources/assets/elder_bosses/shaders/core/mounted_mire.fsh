#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
in vec2 tile;
in vec2 patchCoord;
in float opacity;
flat in float mode;
flat in float frame;
out vec4 fragColor;

// All detail lives on the block's 16x16 grid. Quantize the wavefront as well
// as the highlights, so the rings don't slide smoothly across pixel edges.
float steps(float x, float n) {
    return floor(clamp(x, 0.0, 1.0) * n + 0.5) / n;
}

void main() {
    vec2 cell = floor(tile * 64.0);
    vec2 uv = (cell + 0.5) / 64.0;
    vec3 mud = texture(Sampler0, uv).rgb;
    float alpha = opacity;
    float grain = mud.b - 0.245;
    float cycle = frame * 0.062831853;
    if (mode < 0.5) {
        // Dark sediment between the ridges, with cold flecks on the raised pixels.
        // Opacity falls on the sloping bank. The cave floor stays submerged inland.
        float basin = texture(Sampler0, (floor(cell.yx * 0.25) + 0.5) / 64.0).g;
        float sheen = sin(dot(cell, vec2(0.07363108, 0.12271846)) + cycle + basin * 13.0);
        float ridge = steps((grain + 0.03) * 6.0, 4.0);
        float light = step(0.89, sheen) * step(0.057, grain);
        float shallows = steps((basin - 0.12) * 6.0, 4.0);
        // Vary the colour, never the coverage. A glass light well must not show through.
        mud *= 0.39 + 0.19 * shallows + 0.21 * ridge;
        mud += vec3(0.079, 0.116, 0.16) * light;
    } else if (mode > 250.0) {
        // Vertical folds follow the horse. Flowing highlights dissolve into the
        // same world-locked 1/16-block texels as the pool below the waterline.
        vec2 fold = floor((patchCoord + 1.0) * vec2(32.0, 64.0));
        float column = texture(Sampler0, vec2((fold.x + .5) / 64.0, 11.5 / 64.0)).b;
        float blend = steps((fold.y - 1.0 + 8.0 * (column - 0.25)) / 10.0, 6.0);
        float drift = floor(frame * 0.16);
        vec2 streakUV = vec2(fold.x, mod(floor(fold.y * 0.5) + drift, 16.0) + 22.0);
        vec3 streak = texture(Sampler0, (streakUV + .5) / 64.0).rgb;
        vec3 body = texture(Sampler0, (vec2(fold.x, floor(fold.y * 0.25)) + .5) / 64.0).rgb;
        body *= 0.53 + 0.31 * steps((column - 0.17) * 5.0, 4.0);
        body += step(0.35, streak.b) * vec3(0.034, 0.047, 0.075);
        mud = mix(mud * 0.49, body, blend);
    } else {
        bool pool = mode == 128.0;
        bool heavy = mode >= 140.0;
        float radius = pool ? 3.5 : heavy ? 4.0 : 1.25;
        vec2 p = patchCoord + (uv - tile) * (4.0 / radius);
        float r = length(p);
        if (pool) {
            float front = r + grain * 0.34 + 0.047 * sin(p.x*9.0 + p.y*7.0 + cycle);
            float runnel = abs(front - 0.69 - 0.04 * sin(cycle * 2.0));
            mud *= 0.41 + 0.17 * steps(front, 5.0);
            mud += vec3(0.11,0.15,0.18) * step(runnel, 0.037) * step(0.0, grain);
            alpha *= 1.0 - steps((front - 0.52) * 2.15, 6.0);
        } else {
            // A sunken footprint, a lifted rim, then a broken secondary ripple.
            float age = (mode - (heavy ? 140.0 : 1.0)) * 0.01;
            float reach = 0.15 + 0.78 * age * (1.65 - 0.65 * age);
            float d = r + grain * 0.20 - reach;
            float rim = 1.0 - steps(abs(d) * radius * 10.0, 3.0);
            float wave = 1.0 - steps(abs(d + 0.19) * radius * 13.0, 2.0);
            float trough = 1.0 - steps((d + 0.145) * 7.0, 4.0);
            float raised = max(rim, wave * step(0.25, age) * 0.5) * (0.75 + grain);
            mud = mix(mud * 0.28, vec3(0.56,0.63,0.75), raised);
            alpha *= max(raised, trough * (1.0 - age) * 0.81) * (1.0 - age*age);
        }
    }
    if (alpha < 0.005) discard;
    fragColor = vec4(mud, alpha) * ColorModulator;
}
