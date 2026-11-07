#version 150
in vec4 vertexColor;
in vec2 effectUv;
uniform vec4 ColorModulator;
out vec4 fragColor;
void main() {
    vec2 uv = effectUv;
    float mask = smoothstep(0.0, 0.12, uv.x) * smoothstep(0.0, 0.12, 1.0 - uv.x);
    fragColor = vertexColor * ColorModulator;
    fragColor.a *= mask;
    if (fragColor.a < 0.004) discard;
}
