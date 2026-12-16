#version 330
#moj_import <minecraft:dynamictransforms.glsl>
uniform sampler2D Sampler0;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    // The vertex stage uses raw UVs. TextureMat carries radius and glow power.
    float radius = max(TextureMat[0][0], 1e-7);
    float power = TextureMat[1][1];
    vec2 p = 2.0 * texCoord0 - 1.0;
    float px = max(length(dFdx(p)), length(dFdy(p)));
    float r = length(p);
    float edge = max(abs(p.x), abs(p.y));
    if (TextureMat[0][1] > 0.5) {
        // An unlit foreground body must still block the photosphere at new moon.
        float shadow = 1.0 - smoothstep(radius-0.5*px, radius+0.5*px, edge);
        if (shadow < 0.001) discard;
        fragColor = vec4(0.013, 0.017, 0.033, shadow * ColorModulator.a);
        return;
    }
    vec4 body = texture(Sampler0, clamp(0.5 + 0.5*p/radius, 0.001, 0.999));
    float mask = body.a * (1.0 - smoothstep(radius-0.5*px, radius+0.5*px, edge));
    vec3 tint = ColorModulator.rgb;
    float d = max(0.0, r/radius-1.0);
    float rim = exp(-3.6*d);
    float haze = exp(-0.85*d);
    float falloff = 0.62*rim + 0.38*haze;
    body.rgb = mix(body.rgb, mix(tint,vec3(1.0),0.83), smoothstep(0.45,1.0,power)*0.9);
    // Suppress broad glare during totality while retaining a thin bright corona.
    float coverage = TextureMat[0][2];
    falloff = mix(falloff, 0.75*exp(-5.0*max(0.0,edge/radius-1.0)) + 0.08*haze, coverage);
    float halo = clamp(power * falloff, 0.0, 1.0) * (1.0-smoothstep(0.76,1.0,r));
    float opacity = mask + (1.0-mask)*halo;
    if (opacity < 0.001) discard;
    vec3 rgb = (mask*body.rgb + (1.0-mask)*halo*tint)/opacity;
    fragColor = vec4(rgb, opacity*ColorModulator.a);
}
