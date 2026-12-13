#version 150
in vec4 vertexColor;
in vec2 effectUv;
uniform vec4 ColorModulator;
uniform float EffectTime;
uniform float Progress;
uniform float PulseCount;
uniform vec3 CueColor;
uniform float Success;
out vec4 fragColor;
void main() {
    vec2 p = abs(floor((effectUv * 2.0 - 1.0) * 40.0) + 0.5) / 40.0;
    float hi = max(p.x, p.y), lo = min(p.x, p.y);
    float t = clamp(Progress, 0.0, 1.0);
    if (Success > 0.5) {
        // The gold glint is reserved for a confirmed guard.
        float life = 1.0 - t;
        float spike = (1.0 - smoothstep(0.02, 0.06, lo + hi * 0.055)) * step(hi, 0.95 * life);
        float diamond = 1.0 - smoothstep(0.12 * life, 0.29 * life + 0.01, hi + lo);
        float sparks = step(hi - lo, 0.042) * step(abs(hi - (0.18 + 0.54 * t)), 0.08);
        float alpha = max(diamond, max(sparks, spike)) * life;
        if (alpha < 0.01) discard;
        fragColor = vec4(mix(vec3(1.0, 0.62, 0.20), vec3(1.0, 0.98, 0.86),
                max(diamond, spike)), alpha) * vertexColor * ColorModulator;
        return;
    }
    // Leave the face unobstructed. The four brackets close exactly at contact.
    float radius = mix(0.70, 0.29, t * t);
    float edge = abs(hi - radius);
    if (edge > 0.095 || lo < radius - 0.25) discard;
    float rim = 1.0 - smoothstep(0.04, 0.09, edge);
    float white = step(edge, 0.022) * smoothstep(0.0, 0.9, t);
    float pulse = 0.84 + 0.16 * cos(t * PulseCount * 6.2831853);
    float glint = 0.88 + 0.12 * sin(EffectTime * 5.0);
    vec3 color = mix(CueColor, vec3(1.0, 0.97, 0.9), white * glint);
    fragColor = vec4(color, rim * pulse) * vertexColor * ColorModulator;
}
