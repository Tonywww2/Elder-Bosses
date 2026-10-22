#version 150
uniform vec4 ColorModulator;
uniform float GameTime;
in vec4 vertexColor;
in vec2 effectUv;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(vec2 p, float period) {
    vec2 cell = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec2(mod(cell.x, period), cell.y)),
                   hash(vec2(mod(cell.x + 1.0, period), cell.y)), f.x),
               mix(hash(vec2(mod(cell.x, period), cell.y + 1.0)),
                   hash(vec2(mod(cell.x + 1.0, period), cell.y + 1.0)), f.x), f.y);
}
void main() {
    // Minecraft supplies a common clock at draw time, including deferred Curios buffers.
    float t = GameTime * 1200.0;
    float u = effectUv.x, v = effectUv.y * 2.0 - 1.0;
    float edge = 1.0 - smoothstep(0.65, 1.0, abs(v));
    if (edge * vertexColor.a * ColorModulator.a <= 0.0) discard;
    float broad = noise(vec2(u * 24.0 - t * 1.2, v * 4.0 + t * 0.3), 24.0);
    float fine = noise(vec2(u * 96.0 + t * 5.0, t * 1.7), 96.0);
    float path = (broad - 0.5) * 0.62 + (fine - 0.5) * 0.22;
    float d = abs(v - path);
    float breaks = smoothstep(0.38, 0.72, noise(vec2(u * 18.0 - t * 2.4, t * 0.7), 18.0));
    float arc = (1.0 - smoothstep(0.018, 0.09, d)) * breaks;
    float branch = 0.0;
    // The branch gate is exactly zero here; retain the original noise wherever visible.
    if (broad > 0.52) {
        float branchPath = -0.28 + (noise(vec2(u * 48.0 - t * 3.0, t * 2.1), 48.0) - 0.5) * 0.6;
        branch = (1.0 - smoothstep(0.012, 0.06, abs(v - branchPath)))
                 * smoothstep(0.52, 0.82, broad);
    }
    float discharge = smoothstep(0.64, 0.87, noise(vec2(u * 16.0 - t * 3.0, t * 1.1), 16.0));
    float fork = (1.0 - smoothstep(0.04, 0.16,
                 abs(sin(u * 100.530965 + v * 8.0 + (fine - 0.5) * 2.5 - t * 8.0))))
                 * discharge * smoothstep(0.04, 0.28, d);
    float phase = fract(u * 3.0 - t * 0.42);
    float sparkDistance = min(phase, 1.0 - phase) / 0.018;
    float spark = exp(-sparkDistance * sparkDistance - d * d * 18.0);
    float sparkGlow = exp(-sparkDistance * sparkDistance * 0.12 - d * d * 5.0) * 0.18;
    float corona = exp(-v * v * 2.0) * (0.07 + broad * 0.20);
    float glow = exp(-d * d * 35.0) * breaks * 0.20;
    float pulse = 0.85 + 0.15 * sin(t * 21.0 + u * 37.699112);
    float alpha = min(0.9, corona + glow + sparkGlow + arc * 0.60 + branch * 0.32 + fork * 0.48 + spark * 0.80)
                  * edge * pulse * vertexColor.a * ColorModulator.a;
    if (alpha < 0.003) discard;
    vec3 gold = mix(vec3(0.85, 0.48, 0.10), vec3(0.96, 0.81, 0.40), broad);
    vec3 color = mix(gold, vec3(1.0, 0.99, 0.89), clamp(arc * 0.7 + fork * 0.8 + spark, 0.0, 1.0));
    fragColor = vec4(color * vertexColor.rgb * ColorModulator.rgb, alpha);
}
