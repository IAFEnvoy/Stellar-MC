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
    vec4 body = texture(Sampler0, clamp(0.5 + 0.5*p/radius, 0.001, 0.999));
    float mask = body.a * (1.0 - smoothstep(radius-0.5*px, radius+0.5*px, edge));
    vec3 tint = ColorModulator.rgb;
    // Subpixel objects get a visible core and diffuse colour until resolved.
    float resolved = smoothstep(1.4,4.0,radius/px);
    mask *= resolved;
    float dist = r/px;
    float core = 1.0-smoothstep(1.3,3.0,dist);
    float point = core + 0.54*exp(-dist*dist/37.0);
    float limb = 0.34*exp(-3.2*max(0.0,r/radius-1.0));
    float falloff = mix(point,limb,resolved);
    tint = mix(tint,vec3(1.0),0.42*core*(1.0-resolved));
    float halo = clamp(power * falloff, 0.0, 1.0) * (1.0-smoothstep(0.76,1.0,r));
    float opacity = mask + (1.0-mask)*halo;
    // The quad is aligned to the projected equator. A signed opening
    // selects the near half of the ring and compresses its minor axis.
    float outer = TextureMat[3][3];
    if (outer > 1.0 && resolved > 0.0) {
        float opening = TextureMat[2][2];
        float minor = max(abs(opening), 0.5 * px / radius);
        vec2 q = p / radius;
        float d = length(vec2(q.x, q.y / minor));
        float aa = min(0.24, 0.5 * fwidth(d));
        float band = smoothstep(1.25-aa,1.25+aa,d) * (1.0-smoothstep(outer-aa,outer+aa,d));
        float gap = smoothstep(1.96-aa,1.96+aa,d) * (1.0-smoothstep(2.04-aa,2.04+aa,d));
        float ring = resolved * band * (1.0-0.9*gap) * (0.76 + 0.12*cos(39.0*d));
        if (q.y * opening <= 0.0) ring *= 1.0-mask;
        vec3 rings = mix(tint,vec3(1.0,0.92,0.78),0.55);
        vec3 base = mask*body.rgb + (1.0-mask)*halo*tint;
        opacity = ring + (1.0-ring)*opacity;
        if (opacity < 0.001) discard;
        fragColor = vec4(mix(base,rings,ring)/opacity,opacity*ColorModulator.a);
        return;
    }
    if (opacity < 0.001) discard;
    vec3 rgb = (mask*body.rgb + (1.0-mask)*halo*tint)/opacity;
    fragColor = vec4(rgb, opacity*ColorModulator.a);
}
