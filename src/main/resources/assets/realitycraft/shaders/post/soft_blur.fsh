#version 330
#extension GL_ARB_separate_shader_objects : require

// One direction of a wide blur, drawn at 480x270 so it stays cheap on small graphics cards.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec2 BlurDir;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = BlurDir / OutSize;
    vec3 c = texture(InSampler, texCoord).rgb * 0.19;
    c += (texture(InSampler, texCoord + px * 1.5).rgb + texture(InSampler, texCoord - px * 1.5).rgb) * 0.17;
    c += (texture(InSampler, texCoord + px * 3.5).rgb + texture(InSampler, texCoord - px * 3.5).rgb) * 0.12;
    c += (texture(InSampler, texCoord + px * 6.0).rgb + texture(InSampler, texCoord - px * 6.0).rgb) * 0.075;
    c += (texture(InSampler, texCoord + px * 9.0).rgb + texture(InSampler, texCoord - px * 9.0).rgb) * 0.04;
    fragColor = vec4(c, 1.0);
}
