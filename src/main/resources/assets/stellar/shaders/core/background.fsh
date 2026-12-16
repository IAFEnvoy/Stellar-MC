#version 330
in vec2 local;
in vec3 radiance;
flat in float cloud;
out vec4 fragColor;
void main() {
    float r2=dot(local,local);
    float profile=mix(.91*exp(-8.*r2)+.09*exp(-2.6*r2),exp(-3.*r2),cloud);
    fragColor=vec4(radiance*profile*(1.-smoothstep(.65,1.,r2)),0.);
}
