#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D SoftSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 SoftSize;
};

layout(std140) uniform LookConfig {
    vec4 Shadows;    // rgb tint, a = saturation
    vec4 Highlights; // rgb tint, a = contrast
    vec4 Lens;       // bloom, vignette, grain, lifted blacks
    float Exposure;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec3 soft = texture(SoftSampler, texCoord).rgb;
    // glow only from bright, warm or coloured light sources
    float peak = max(soft.r, max(soft.g, soft.b));
    c += soft * smoothstep(0.78, 1.05, peak) * Lens.x * (1.0 - c * 0.7);
    c *= Exposure;
    // gentle film shoulder keeps snow and lamps from clipping
    c = mix(c, 1.0 - exp(-c * 2.2), smoothstep(0.85, 1.4, max(c.r, max(c.g, c.b))) * 0.6);
    float l = luma(c);
    c = mix(vec3(l), c, Shadows.a);
    // tint lamps and skin, but let snow and clouds stay white
    vec3 tint = mix(Shadows.rgb, Highlights.rgb, smoothstep(0.08, 0.7, l));
    c *= mix(tint, vec3(1.0), smoothstep(0.6, 0.98, l) * 0.7);
    c = (c - 0.42) * Highlights.a + 0.42;
    c = c * (1.0 - Lens.w) + Lens.w;
    vec2 d = (texCoord - 0.5) * vec2(1.0, 0.85);
    c *= 1.0 - Lens.y * smoothstep(0.12, 0.62, dot(d, d) * 1.6);
    float n = fract(sin(dot(floor(texCoord * OutSize / 1.5), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    c += n * Lens.z;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
