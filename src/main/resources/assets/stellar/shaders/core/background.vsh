#version 330
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 local;
out vec3 radiance;
flat out float cloud;
void main() {
    cloud=step(.5,UV0.x);
    vec2 offset=UV0-vec2(cloud,0.);
    local=sign(offset);
    vec3 center=mat3(ModelViewMat)*Position;
    // Keep unresolved stars in pixel space. Only extended nebulae have angular size.
    gl_Position=ProjMat*vec4(100.*center,1.);
    if(cloud>.5) {
        gl_Position+=ProjMat*vec4(100.*offset,0.,0.);
    } else {
        vec2 pixel=vec2(TextureMat[0][0],TextureMat[1][1]);
        float radius=clamp(abs(offset.y)*950.,1.8,4.1);
        gl_Position.xy+=local*radius*pixel*gl_Position.w;
    }
    float flicker=1.+.095*sin(TextureMat[2][2]*3.+dot(Position,vec3(73.,513.,241.)));
    radiance=Color.rgb*Color.a*ColorModulator.rgb*mix(2.4*flicker,1.35,cloud);
}
