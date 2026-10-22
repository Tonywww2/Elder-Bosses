#version 150
in vec4 vertexColor;
in vec2 effectUv;
uniform vec4 ColorModulator;
uniform int EffectMode;
uniform sampler2D Sampler0;
out vec4 fragColor;
void main() {
    vec2 uv = effectUv;
    float mask;
    if (EffectMode == 1) {
        // Geometry owns the tapered outline. Shared UVs keep the pixel veins
        // continuous across both halves of each folded petal.
        fragColor = texture(Sampler0, uv) * vertexColor * ColorModulator;
    } else {
        mask = smoothstep(0.0, 0.12, uv.x) * smoothstep(0.0, 0.12, 1.0 - uv.x);
        fragColor = vertexColor * ColorModulator;
        fragColor.a *= mask;
    }
    if (fragColor.a < 0.004) discard;
}
