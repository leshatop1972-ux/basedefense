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

float hash(vec2 p) {
    p=fract(p*vec2(0.1031,0.11369));
    p+=dot(p,p.yx+33.33);
    return fract((p.x+p.y)*p.x);
}
float valueNoise(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
}
float cloud(vec2 p) {
    mat2 rot=mat2(.80,-.60,.60,.80);
    float n=.54*valueNoise(p);
    p=rot*p*2.04+vec2(9.3,13.7);
    n+=.27*valueNoise(p);
    p=rot*p*2.09+vec2(17.2,3.4);
    n+=.135*valueNoise(p);
    if(Detail>1.5) n+=.055*valueNoise(rot*p*2.1+4.7);
    return n;
}
void main() {
    vec3 d=normalize(ray);
    float h=max(0.0,d.y);
    float intensity=smoothstep(.045,.93,Rain);
    float storm=smoothstep(.62,1.0,Rain);
    float light=max(.14,Day);
    vec3 top=mix(vec3(.055,.081,.135),vec3(.35,.50,.65),light);
    vec3 haze=mix(vec3(.11,.14,.20),vec3(.68,.73,.78),light);
    vec3 background=mix(haze,top,pow(h,.38));
    // Intersect two physical cloud-height planes, with slower distant movement and depth parallax.
    vec2 drift=vec2(.0018,.0008)*Clock + Drift;
    vec2 p=d.xz/(.16+h)*2.2+CameraXZ+drift;
    float macro=cloud(p*.56+vec2(4.0,8.0));
    float layer=cloud(p+vec2(macro*1.25,-macro*.8));
    float upper=cloud(d.xz/(.32+h)*4.4+CameraXZ*.65+drift*.53+vec2(31.2,19.5));
    float threshold=mix(.59,.30,intensity);
    // Breaks in the sky survive even at the peak; storm fronts have thick, distinct bellies.
    float coverage=smoothstep(threshold-.08,threshold+.11,layer*.83+macro*.17);
    float depth=smoothstep(threshold-.02,threshold+mix(.34,.25,storm),layer+.12*macro);
    float lit=clamp(.48+2.7*(layer-cloud(p+vec2(.16,.11))),0.0,1.0);
    float lining=pow(clamp(1.0-depth,0.0,1.0),2.2)*coverage;
    vec3 high=mix(vec3(.18,.23,.32),vec3(.74,.78,.82),light);
    vec3 low=mix(vec3(.075,.10,.17),vec3(.23,.29,.38),light);
    low=mix(low,vec3(.085,.105,.15)*(light*.7+.3),storm*.78);
    vec3 col=mix(background,high,smoothstep(.41,.72,upper)*.43);
    vec3 billow=mix(high,low,depth*.83+.06);
    billow+=vec3(.13,.15,.19)*lit*light*(1.0-.36*storm);
    billow+=vec3(.20,.23,.27)*lining*light*(1.0-.24*storm);
    col=mix(col,billow,coverage);
    // Sheet lightning: the whole canopy blooms, but thick cloud knots stay visible.
    float flash=StormFlash*(.44+.56*coverage);
    col=mix(col,vec3(.72,.83,1.0),flash*(.72-.28*depth));
    col+=vec3(.08,.13,.25)*flash*lining;
    float horizon=smoothstep(.015,.22,d.y);
    col=mix(Horizon,col,horizon);
    float alpha=smoothstep(.03,.17,Rain)*smoothstep(-.12,.025,d.y);
    fragColor=vec4(clamp(col,0.0,1.0),alpha);
}
