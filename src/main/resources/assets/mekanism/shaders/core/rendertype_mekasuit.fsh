#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec4 shadedVertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

bool shouldTint(float red, float green, float blue);

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.5) {
        discard;
    }
    if (shouldTint(color.r, color.g, color.b)) {
        color *= shadedVertexColor * ColorModulator;
    } else {
        color *= vertexColor * ColorModulator;
    }
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}

bool shouldTint(float red, float green, float blue) {
    float minC = min(min(red, green), blue);
    float maxC = max(max(red, green), blue);
    float delta = maxC - minC;
    //Calculate Saturation and Value components of HSV
    float saturation = maxC == 0.0 ? 0.0 : delta / maxC;
    float value = maxC;
    return value >= 0.48 && saturation <= 0.15;
}
