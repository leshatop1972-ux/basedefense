#version 150
in vec3 ray;
out vec4 fragColor;
uniform float Rain;
uniform float Day;
uniform float StormFlash;
uniform float Clock;
uniform vec2 CameraXZ;
uniform vec2 Drift;
uniform float Detail;
uniform vec3 Horizon;
uniform float Eternal;
uniform vec3 SunDir;

float hash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));
    p+=dot(p,p.yx+33.33);
    return fract((p.x+p.y)*p.x);
}
float noise2(vec2 p) {
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);
}
const mat2 ROT=mat2(.80,-.60,.60,.80);
float billows(vec2 p) {
    float n=.53*noise2(p);
    p=ROT*p*2.03+vec2(9.3,13.7);
    n+=.29*noise2(p);
    p=ROT*p*2.09+vec2(17.2,3.4);
    n+=.13*noise2(p);
    if(Detail>1.5)n+=.05*noise2(ROT*p*2.1+4.7);
    return n;
}
vec3 stormCanopy(vec3 d,float h) {
    float intensity=smoothstep(.045,.93,Rain);
    float storm=smoothstep(.62,1.0,Rain);
    float light=max(.10,Day);
    float dusk=(1.0-abs(SunDir.y))*smoothstep(.05,.38,Day);
    vec3 top=mix(vec3(.025,.043,.085),vec3(.28,.44,.65),light);
    vec3 haze=mix(vec3(.075,.100,.15),vec3(.60,.68,.76),light);
    haze+=vec3(.11,.035,-.015)*dusk*(1.0-storm);
    vec3 background=mix(haze,top,pow(h,.42));
    vec2 drift=vec2(.0018,.0008)*Clock+Drift;
    vec2 p=d.xz/(.16+h)*2.3+CameraXZ+drift;
    // Low-frequency front and finer turbulent contours. Only the main canopy uses 3/4 octaves.
    float front=noise2(p*.51+vec2(4.0,8.0));
    float mass=billows(p+vec2(front*1.19,-front*.73));
    vec2 farP=d.xz/(.34+h)*3.7+CameraXZ*.67+drift*.42+vec2(31.2,19.5);
    float highCloud=.66*noise2(farP)+.34*noise2(ROT*farP*2.02);
    float threshold=mix(.60,.35,intensity);
    float field=mass*.81+front*.19;
    float coverage=smoothstep(threshold-.065,threshold+.115,field);
    float depth=smoothstep(threshold-.025,threshold+mix(.39,.34,storm),mass+.075*front);
    // One directional coarse shadow tap instead of a second full multi-octave evaluation.
    vec2 sun=normalize(SunDir.xz+vec2(.04,.07));
    float shadow=clamp(.52+2.0*(noise2(p)-noise2(p+sun*.28)),0.0,1.0);
    float facing=max(0.0,dot(d,normalize(SunDir)));
    float corona=facing*facing; corona*=corona;
    float edge=coverage*(1.0-depth)*(1.0-depth);
    vec3 pale=mix(vec3(.12,.16,.23),vec3(.72,.77,.83),light);
    vec3 deep=mix(vec3(.035,.052,.096),vec3(.18,.24,.33),light);
    deep=mix(deep,vec3(.105,.139,.193)*(.4+.6*light),storm*.72);
    vec3 billow=mix(pale,deep,depth*.90+.04);
    billow+=vec3(.10,.125,.16)*shadow*(.38+.62*depth)*light;
    billow+=vec3(.22,.24,.27)*edge*(.35+.65*corona)*light*(1.0-storm*.45);
    billow+=vec3(.14,.075,.025)*edge*dusk*(1.0-storm);
    vec3 col=mix(background,pale,smoothstep(.39,.73,highCloud)*.38);
    col=mix(col,billow,coverage);
    // Diffuse sheet lightning through the mass, with bright rims and dark cloud cores.
    float flash=StormFlash*(.36+.64*coverage);
    col=mix(col,vec3(.70,.82,1.0),flash*(.76-.35*depth));
    col+=vec3(.08,.13,.22)*flash*edge;
    return col;
}
vec3 hauntedCanopy(vec3 d,float h) {
    // The event is an enveloping ceiling, not ordinary black thunderclouds.
    vec2 p=d.xz/(.40+h)*3.0+CameraXZ*.83+vec2(.0016,-.0011)*Clock;
    float wide=noise2(p*.61);
    float thin=noise2(ROT*p*1.64+vec2(7.1,wide*2.1));
    float strata=.56*wide+.44*thin;
    vec3 base=Horizon*(.66+.49*strata);
    vec3 veil=Horizon*vec3(.94,.99,1.07)*(.94+.09*sin(h*9.0+strata*3.0));
    return mix(base,veil,smoothstep(.0,.76,h)*.70) + vec3(.025,.035,.055)*StormFlash;
}
void main() {
    vec3 d=normalize(ray);
    float h=max(0.0,d.y);
    float horizon=smoothstep(.012,.23,d.y);
    float e=smoothstep(.015,.96,Eternal);
    vec3 col;
    if(e>.985) col=hauntedCanopy(d,h); // skip expensive storm noise when completely enveloped
    else {
        col=stormCanopy(d,h);
        if(e>.001)col=mix(col,hauntedCanopy(d,h),e);
    }
    col=mix(Horizon,col,horizon);
    float alpha=max(smoothstep(.03,.17,Rain),e)*smoothstep(-.12,.025,d.y);
    fragColor=vec4(clamp(col,0.0,1.0),alpha);
}
