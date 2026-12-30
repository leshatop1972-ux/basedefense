#version 150
uniform vec4 ColorModulator;
uniform float Clock;
uniform float SkyDay;
uniform float StormFlash;
uniform float FogStart;
uniform float FogEnd;
in vec4 data;
in vec2 uv;
in float distanceToCamera;
out vec4 fragColor;
void main() {
    float angle=atan(uv.y,uv.x);
    float extent=(.67+.33*data.a)*(1.0+.11*sin(angle*5.0+1.1)+.065*sin(angle*9.0-1.8));
    float boundary=extent-length(uv);
    float edge=smoothstep(0.0,.10,boundary);
    if(edge<.001) discard;
    // Continuous coordinates span several blocks: waves do not restart at Minecraft block edges.
    float t=Clock;
    float phase=fract(t*1.14+0.24);
    float ring1=exp(-pow((length(uv-vec2(.35,-.28))-phase*1.65)*45.0,2.0))*(1.0-phase);
    float p2=fract(t*.93+.64);
    float ring2=exp(-pow((length(uv-vec2(-.32,.37))-p2*1.55)*45.0,2.0))*(1.0-p2);
    float ripple=(ring1+ring2)*data.b;
    float cloud=.50+.23*sin(uv.x*4.0+uv.y*2.7+t*.28)+.14*sin(uv.y*6.0-uv.x*3.5+t*.17);
    float reflected=pow(clamp(data.g,0.0,1.0),2.4);
    vec3 dark=mix(vec3(.06,.10,.16),vec3(.17,.24,.30),SkyDay);
    vec3 bright=mix(vec3(.22,.32,.46),vec3(.66,.75,.82),SkyDay);
    vec3 water=mix(dark,bright,clamp(.06+cloud*reflected*.82+ripple*.27,0.0,1.0));
    water+=(vec3(.31,.47,.70)*StormFlash)*(.3+.7*reflected);
    water*=.58+.42*data.r;
    float alpha=edge*data.a*(.24+.40*reflected+.10*ripple);
    float fog=1.0-smoothstep(FogStart,max(FogStart+.1,FogEnd),distanceToCamera);
    fragColor=vec4(water,alpha*fog)*ColorModulator;
}
