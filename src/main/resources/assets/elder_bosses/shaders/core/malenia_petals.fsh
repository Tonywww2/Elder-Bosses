#version 150
in vec4 vertexColor;
in vec2 effectUv;
uniform vec4 ColorModulator;
uniform sampler2D Sampler0;
out vec4 fragColor;
void main() {
    // The mesh owns the outline; petal veins always come from this texture.
    fragColor = texture(Sampler0, effectUv) * vertexColor * ColorModulator;
    if (fragColor.a < 0.004) discard;
}
