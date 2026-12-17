#version 330
#moj_import <minecraft:dynamictransforms.glsl>
in vec2 texCoord0;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 a=fract(p.xyx*vec3(.1031,.1030,.0973));
    a+=dot(a,a.yzx+33.33);
    return fract((a.x+a.y)*a.z);
}
float noise(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
// Periodic azimuthal advection; inner streamlines rotate faster.
float gas(float r,float phi,float t) {
    float a=phi-t;
    float b=phi-2.*t;
    float w=noise(vec2(6.*r+cos(a),3.*sin(a)+r));
    float u=r+.026*w+.014*sin(3.*a+r*5.);
    float slow=noise(vec2(17.*u+sin(3.*a),5.*cos(a)+r));
    float fast=noise(vec2(39.*u+cos(2.*b),7.*sin(b)+r));
    float fine=noise(vec2(90.*u+sin(5.*b),11.*cos(2.*b)));
    float blur=smoothstep(.012,.08,fwidth(r));
    float density=mix(fast,slow,smoothstep(1.,3.,r));
    density=mix(density,0.5,blur*.76);
    fine=mix(fine,.5,blur);
    float clumps=1.+.29*sin(3.*a+r*1.8)+.17*cos(5.*b-2.1*r);
    return clumps*(.14+2.6*pow(.58*density+.24*mix(slow,.5,blur)+.18*fine,2.3));
}
uniform sampler2D Sampler0;
// Schwarzschild null orbit in the ray plane, u = critical impact parameter / radius.
// Step to the exact polar angle of the disk node, then to its antipode.
vec2 slope(vec2 uv) { return vec2(uv.y,uv.x*(.577350269*uv.x-1.)); }
vec2 advance(vec2 uv,float angle) {
    float h=angle/12.;
    for(int i=0;i<12;i++) {
        vec2 k1=slope(uv), k2=slope(uv+.5*h*k1);
        vec2 k3=slope(uv+.5*h*k2), k4=slope(uv+h*k3);
        uv+=h*(k1+2.*(k2+k3)+k4)/6.;
        // Freeze captured or escaped rays so a later crossing cannot resurrect them.
        if(uv.x>2.598 || uv.x<0.) return vec2(3.,0.);
    }
    return uv;
}
float emission(float u,vec2 node,float t,float azimuthParity) {
    // Captured/escaped rays use u=3. Keep the shift finite even where edge=0.
    // Avoid divergent returns: gas() uses derivatives across neighboring fragments.
    float radius=max(1.,1./max(.19,u));
    float edge=smoothstep(1.16,1.42,radius)*(1.-smoothstep(2.75,4.6,radius));
    float speed=.52/sqrt(radius);
    float shift=sqrt(1.-.57735/radius)/(1.+speed*node.x);
    float azimuth=atan(azimuthParity*node.y,node.x+1e-7);
    return edge*gas(radius,azimuth,t)*pow(shift,3.)*5.2/(.45+radius*radius);
}
void main() {
    float t=TextureMat[2][2];
    vec2 q=(texCoord0*2.-1.)/TextureMat[0][0];
    float tilt=TextureMat[1][0];
    vec2 p=mat2(cos(tilt),-sin(tilt),sin(tilt),cos(tilt))*q;
    float r=max(length(p),.00001), aa=max(.003,fwidth(r));
    vec2 dir=p/r;
    float angle=atan(.115,-dir.y);
    vec2 node=normalize(vec2(dir.x*sin(angle),cos(angle)*1.00659));
    vec2 ray=advance(vec2(0.,1./r),angle);
    float direct=emission(ray.x,node,t,1.);
    ray=advance(ray,3.14159265);
    // Mirror the azimuth of the lower lensed image while sharing the disk clock.
    float secondary=emission(ray.x,-node,t,-1.);
    float disk=direct+secondary*.84*exp(-direct);
    float photon=.78*exp(-abs(r-1.)/aa)+.17*exp(-abs(r-1.)*18.);
    float haze=.18*exp(-2.7*abs(r-1.26))+.24*exp(-abs(p.y)*4.-.28*p.x*p.x);
    float light=(disk+photon+haze)*TextureMat[1][1];
    vec3 tint=ColorModulator.rgb;
    vec3 glow=1.-exp(-light*mix(tint*tint,vec3(1.,.94,.90),smoothstep(.15,2.,light))*1.75);
    // Screen-space thin lens. Project the displaced ray with the same view as the quad.
    vec2 screen=gl_FragCoord.xy/vec2(textureSize(Sampler0,0));
    float bend=TextureMat[3][3]*3.61/max(1.,r*r)*(1.-smoothstep(2.6,4.95,r));
    vec2 delta=-q*bend;
    vec2 dx=dFdx(q),dy=dFdy(q);
    float det=dx.x*dy.y-dx.y*dy.x;
    vec2 pixels=vec2(dy.y*delta.x-dy.x*delta.y,dx.x*delta.y-dx.y*delta.x)/max(det,1e-14);
    float w=gl_FragCoord.w;
    vec2 src=screen+pixels*w/max(w-dot(pixels,vec2(dFdx(w),dFdy(w))),1e-9)/vec2(textureSize(Sampler0,0));
    vec2 border=min(src,1.-src);
    float valid=smoothstep(.002,.045,min(border.x,border.y));
    vec3 sky=mix(texture(Sampler0,screen).rgb,texture(Sampler0,src).rgb,valid);
    sky*=smoothstep(1.-aa,1.+aa,r)*exp(-disk*1.25);
    float fade=1.-smoothstep(4.1,4.95,r);
    fragColor=vec4(glow+sky*(1.-glow),fade*ColorModulator.a);
}
