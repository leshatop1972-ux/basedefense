#version 150
uniform vec4 ColorModulator;
uniform float GameTime;
uniform float FogStart;
uniform float FogEnd;
in vec4 vertexColor;
in vec2 uv;
in float distanceToCamera;
out vec4 fragColor;
void main() {
    vec2 p=uv*2.0-1.0;
    float r=length(p);
    float edge=1.0-smoothstep(0.68,1.0,r+0.07*sin(atan(p.y,p.x)*7.0));
    float t=GameTime*1200.0;
    float phase=fract(t+0.19*sin(p.x*7.0));
    float ring=exp(-pow((length(p-vec2(0.25,-0.15))-phase)*30.0,2.0))*(1.0-phase);
    float wave=sin(p.x*16.0+p.y*6.0+t*8.0)*sin(p.y*18.0-p.x*3.0+t*5.0);
    float streak=exp(-pow((p.y-0.18*sin(p.x*3.5+t*2.0))*8.0,2.0));
    vec3 sky=vec3(0.35,0.48,0.60);
    vec3 rgb=vertexColor.rgb*(0.80+0.20*wave) + sky*(0.24*ring+0.16*streak);
    float fog=1.0-smoothstep(FogStart,max(FogEnd,FogStart+0.1),distanceToCamera);
    fragColor=vec4(rgb,vertexColor.a*edge*fog*(0.48+0.34*ring+0.18*streak))*ColorModulator;
}
