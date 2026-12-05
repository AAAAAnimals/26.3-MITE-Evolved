#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#include <mite:r196_glint.glsl>
layout(location = 2) in vec4 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    float fade = 1.0 - total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    // GL_SRC_COLOR / GL_ONE squares the source RGB at blend time.
    fragColor = vec4(sqrt(mite_glint_energy(Sampler0, texCoord0, 0.76 * GlintAlpha)) * ColorModulator.rgb * fade, ColorModulator.a);
}
