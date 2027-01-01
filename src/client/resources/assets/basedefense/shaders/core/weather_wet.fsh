#version 150
uniform vec4 ColorModulator;
uniform vec2 RipplePhase;
uniform vec3 ReflectionPhase;
uniform float SkyDay;
uniform float StormFlash;
uniform float FogStart;
uniform float FogEnd;
uniform float SkyCover;
uniform vec2 Wind;
uniform float Twilight;
uniform float StormViolet;
uniform float Dawn;
in vec4 data;
in vec2 uv;
in float distanceToCamera;
out vec4 fragColor;
float ring(vec2 p,vec2 center,float phase,float width) {
    float radius=length(p-center);
    return (1.0-smoothstep(width*.25,width,abs(radius-phase*1.67)))*(1.0-phase);
}
void main() {
    float angle=atan(uv.y,uv.x);
    float extent=(.67+.33*data.a)*(1.0+.11*sin(angle*5.0+1.1)+.065*sin(angle*9.0-1.8));
    float boundary=extent-length(uv);
    float edge=smoothstep(0.0,.10,boundary);
    if(edge<.001) discard;
    // Ring waves and coherent wind normal disturbances in the continuous basin coordinates.
    float p1=RipplePhase.x,p2=RipplePhase.y;
    float ripple=(ring(uv,vec2(.35,-.28),p1,.047)+ring(uv,vec2(-.32,.37),p2,.042))*data.b;
    float gust=sin(dot(uv,vec2(11.0,7.4))+ReflectionPhase.x)*length(Wind);
    float cloud=.50+.23*sin(uv.x*4.0+uv.y*2.7+ReflectionPhase.y+gust*.12)+.14*sin(uv.y*6.0-uv.x*3.5+ReflectionPhase.z);
    float reflected=clamp(data.g,0.0,1.0);reflected*=reflected;
    float storm=smoothstep(.55,.95,SkyCover);
    vec3 deep=mix(vec3(.045,.075,.12),vec3(.13,.20,.25),SkyDay);
    vec3 bright=mix(vec3(.18,.28,.42),vec3(.65,.75,.85),SkyDay);
    bright=mix(bright,mix(vec3(.91,.42,.28),vec3(.99,.73,.55),Dawn),Twilight*(1.0-SkyCover*.83)*.65);
    bright=mix(bright,bright*vec3(.70,.77,.86),storm*.54);
    bright=mix(bright,bright*vec3(1.09,.88,1.20),StormViolet*.47);
    deep=mix(deep,deep*vec3(1.16,.90,1.24),StormViolet*.38);
    vec3 water=mix(deep,bright,clamp(.08+cloud*reflected*.85+ripple*.30+gust*.022,0.0,1.0));
    water+=vec3(.30,.43,.65)*StormFlash*(.35+.65*reflected);
    water*=.60+.40*data.r;
    float alpha=edge*data.a*(.22+.44*reflected+.12*ripple);
    float fog=1.0-smoothstep(FogStart,max(FogStart+.1,FogEnd),distanceToCamera);
    fragColor=vec4(water,alpha*fog)*ColorModulator;
}
