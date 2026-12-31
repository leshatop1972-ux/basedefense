#version 150
uniform sampler2D Sampler0;
uniform mat4 InverseProjection;
uniform mat4 InverseView;
uniform vec3 CameraOrigin;
uniform vec3 MistColor;
uniform float Weather;
uniform float SnowStorm;
uniform float Eternal;
uniform float LocalLight;
uniform float Visibility;
uniform float Clock;
uniform vec2 FogDrift;
uniform float Flash;
uniform float Exposure;
uniform float Detail;
in vec2 uv;
out vec4 fragColor;

float hash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));p+=dot(p,p.yx+33.33);
    return fract((p.x+p.y)*p.x);
}
float noise2(vec2 p) {
    vec2 i=floor(p), f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);
}
float density(vec3 p) {
    vec2 drift=FogDrift+vec2(Clock*.014,-Clock*.009);
    vec2 horizontal=p.xz*.083+drift;
    // Smooth broad pockets, with low curling ribbons instead of screen-locked noise.
    float broad=noise2(horizontal+vec2(p.y*.047,-p.y*.031));
    float ribbon=noise2(horizontal*.51+vec2(p.y*.086,-p.y*.074)+vec2(24.1,6.7));
    float n=.60+.57*broad+.18*ribbon;
    if(Detail>1.5)n+=.18*noise2(horizontal*2.13+vec2(p.y*.1,9.2))-.09;
    return n;
}
void main() {
    float depth=texture(Sampler0,uv).r;
    // Sky is treated in the cloud shader; do not lay a second grey screen over lightning.
    if(depth>=.999999){fragColor=vec4(0);return;}
    vec4 v=InverseProjection*vec4(uv*2.0-1.0,depth*2.0-1.0,1.0);
    vec3 view=v.xyz/max(abs(v.w),.00001);
    float dist=length(view);
    if(dist<.35){fragColor=vec4(0);return;}
    vec3 ray=normalize((InverseView*vec4(view,0)).xyz);
    float travel=min(dist,mix(160.0,max(12.0,Visibility*1.35),Eternal));
    // Two deterministic integration samples, not dozens of ray steps or frame-random jitter.
    vec3 p=CameraOrigin+ray*travel*.27;
    float n=density(p);
    if(Detail>1.5||Eternal>.1)n=.56*n+.44*density(CameraOrigin+ray*travel*.72);
    float height=clamp(.82-ray.y*.45,.42,1.18);
    float weatherDepth=travel*.00155*Weather*Weather*height*n*(.30+.70*Exposure);
    weatherDepth+=travel*.0095*SnowStorm*n*height*Exposure;
    float fogDepth=(travel/max(Visibility,2.0))*.56*n*mix(.85,1.0,height);
    // Preserve the light-dependent event range, and let ordinary weather retain distant silhouettes.
    float optical=mix(weatherDepth,fogDepth,Eternal);
    float alpha=1.0-exp(-optical);
    alpha=min(alpha,mix(mix(.20,.44,SnowStorm),.43,Eternal))*smoothstep(.35,2.0,dist);
    vec3 col=MistColor*(.91+.13*n);
    col=mix(col,col*vec3(1.12,.96,.78),Eternal*LocalLight*.30);
    col+=vec3(.14,.20,.30)*Flash*(1.0-.52*Eternal)*Exposure;
    fragColor=vec4(clamp(col,0.0,1.0),alpha);
}
