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
uniform float Twilight;
uniform float StormViolet;
uniform float MoonPhase;
uniform float Clouds;

float hash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));p+=dot(p,p.yx+33.33);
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
float sq(float x){return x*x;}
float nightStars(vec3 d) {
    // The star grid rotates with the celestial sky, rather than sticking to screen coordinates.
    vec3 q=vec3(d.x*SunDir.y+d.y*SunDir.x,d.y*SunDir.y-d.x*SunDir.x,d.z);
    vec2 sphere=vec2(atan(q.z,q.x)*.15915494+.5,asin(clamp(q.y,-1.0,1.0))*.31830989+.5);
    vec2 p=sphere*vec2(208.0,104.0),i=floor(p),f=fract(p);
    float aa=clamp(fwidth(p.x)+fwidth(p.y),.018,.24)*.28;
    float s=hash(i);
    if(s<.935)return 0.0;
    vec2 offset=.22+.56*vec2(hash(i+18.1),hash(i+61.9));
    float r=length(f-offset);
    float radius=mix(.035,.105,hash(i+37.4));
    float core=1.0-smoothstep(radius*.25,radius+aa,r);
    return core*mix(.38,1.0,hash(i+2.8));
}
vec3 celestial(vec3 d,float h,vec3 sky) {
    vec3 sun=normalize(SunDir);
    float solar=max(0.0,dot(d,sun));
    float height=clamp(sun.y,0.0,1.0);
    float trans=(1.0-Rain*.90)*(1.0-Eternal);
    vec3 gold=mix(vec3(1.0,.61,.34),vec3(1.0,.85,.62),height);
    float halo=pow(solar,22.0)*.18+pow(solar,112.0)*.24;
    float disk=smoothstep(.99948,.99978,solar);
    float sunVisible=smoothstep(-.046,.02,sun.y);
    sky+=gold*halo*trans*sunVisible;
    sky=mix(sky,vec3(1.0,.96,.82),disk*trans*sunVisible);
    float night=(1.0-smoothstep(-.38,-.08,sun.y))*smoothstep(.015,.25,h);
    if(night>.001) {
        float star=nightStars(d)*night*(1.0-Rain*.91);
        sky+=vec3(.68,.79,1.0)*star*.77;
        vec3 moon=-sun;
        float m=max(0.0,dot(d,moon));
        if(m>.970) {
            vec3 across=vec3(moon.y,-moon.x,0);
            vec2 lunar=vec2(dot(d,across),d.z)/.036;
            float r2=dot(lunar,lunar);
            float mask=(1.0-smoothstep(.94,1.035,r2))*step(0.0,m);
            float z=sqrt(max(0.0,1.0-r2));
            float phase=MoonPhase*.78539816;
            float lit=smoothstep(-.09,.09,lunar.x*sin(phase)+z*cos(phase));
            float craters=.86+.14*noise2(lunar*5.8+vec2(9.2,1.3));
            float moonVis=night*(1.0-Rain*.93);
            sky+=vec3(.13,.19,.30)*pow(m,260.0)*moonVis*(.25+.75*(.5+.5*cos(phase)));
            sky=mix(sky,vec3(.16,.20,.28)*.23+vec3(.70,.79,.90)*lit*craters,mask*moonVis);
        }
    }
    return sky;
}
vec3 atmosphere(vec3 d,float h,float dawn,float storm) {
    float light=Day;
    float facing=max(0.0,dot(d,normalize(SunDir)));
    float sunset=Twilight*(1.0-.84*Rain);
    float toward=pow(facing,4.0);
    float low=exp(-h*3.9);
    vec3 top=mix(vec3(.012,.024,.062),vec3(.19,.43,.76),light);
    vec3 distant=mix(vec3(.047,.076,.13),vec3(.53,.73,.87),light);
    top=mix(top,mix(vec3(.29,.27,.48),vec3(.30,.40,.60),dawn),sunset*.67);
    vec3 warm=mix(vec3(.99,.35,.18),vec3(1.0,.66,.43),dawn);
    vec3 rose=mix(vec3(.53,.31,.48),vec3(.69,.51,.60),dawn);
    distant=mix(distant,mix(rose,warm,.30+.70*toward),sunset*(.65+.35*toward));
    vec3 sky=mix(distant,top,pow(h,.40));
    sky+=warm*sunset*toward*low*.17;
    vec3 stormAir=mix(vec3(.028,.040,.087),vec3(.23,.30,.41),light);
    sky=mix(sky,stormAir,storm*.73);
    vec3 lavender=mix(vec3(.047,.032,.081),vec3(.31,.23,.41),light);
    sky=mix(sky,lavender,StormViolet*.38);
    return sky;
}
vec3 canopy(vec3 d,float h) {
    float intensity=smoothstep(.045,.93,Rain);
    float storm=smoothstep(.62,1.0,Rain);
    float light=max(.08,Day);
    float dawn=smoothstep(-.4,.4,SunDir.x);
    float warm=Twilight*(1.0-.72*Rain);
    vec3 background=celestial(d,h,atmosphere(d,h,dawn,storm));
    if(Clouds<.5)return mix(background,vec3(.74,.80,1.0),StormFlash*.48);
    vec2 drift=vec2(.0014,.0006)*Clock+Drift;
    vec2 p=d.xz/(.17+h)*2.5+CameraXZ+drift;
    float front=noise2(p*.51+vec2(4.0,8.0));
    float mass=billows(p+vec2(front*1.20,-front*.71));
    vec2 farP=d.xz/(.35+h)*4.85+CameraXZ*.67+drift*.43+vec2(31.2,19.5);
    float highCloud=.66*noise2(farP)+.34*noise2(ROT*farP*2.02);
    // Clear skies retain scattered cumulus, rainy ones progressively close into storm fronts.
    float clearThreshold=.56+.035*sin(Clock*.0031);
    float threshold=mix(clearThreshold,.32,intensity);
    float field=mass*.83+front*.17;
    float coverage=smoothstep(threshold-.05,threshold+.09,field);
    float depth=smoothstep(threshold-.027,threshold+mix(.23,.34,intensity),mass+.075*front);
    vec2 sun=normalize(SunDir.xz+vec2(.04,.07));
    float shadow=clamp(.52+2.0*(noise2(p)-noise2(p+sun*.24)),0.0,1.0);
    float facing=max(0.0,dot(d,normalize(SunDir)));
    float corona=sq(sq(facing));
    float edge=coverage*sq(1.0-depth);
    vec3 pale=mix(vec3(.115,.155,.24),mix(vec3(.91,.94,.96),vec3(.63,.69,.79),storm),light);
    vec3 deep=mix(vec3(.035,.049,.095),vec3(.44,.52,.62),light);
    deep=mix(deep,mix(vec3(.09,.12,.17),vec3(.105,.139,.193),light),storm*.85);
    vec3 sunsetEdge=mix(vec3(1.0,.56,.31),vec3(1.0,.76,.58),dawn);
    vec3 sunsetCore=mix(vec3(.45,.27,.40),vec3(.50,.48,.60),dawn);
    pale=mix(pale,sunsetEdge,warm*(.54+.40*corona));
    deep=mix(deep,sunsetCore,warm*.50);
    pale=mix(pale,pale*vec3(.96,.89,1.07),StormViolet*.52);
    deep=mix(deep,vec3(.15,.105,.22)*(.47+.53*light),StormViolet*.64);
    vec3 billow=mix(pale,deep,depth*.90+.04);
    billow+=vec3(.09,.112,.145)*shadow*(.38+.62*depth)*light;
    billow+=mix(vec3(.14,.18,.21),sunsetEdge*.20,warm)*edge*(.36+.64*corona)*light;
    // Thin cirrus is a separate high layer; the bright sun/moon remains behind cloud cover.
    float cirrus=smoothstep(.48,.80,highCloud)*mix(.29,.43,intensity);
    vec3 col=mix(background,pale,cirrus);
    col=mix(col,billow,coverage);
    // Twilight-only light shafts in the sky: soft radial scattering through cloud breaks.
    // One cheap noise lookup; no framebuffer blur or ray marching in clear weather.
    if(Detail>1.5 && warm>.15 && facing>.55) {
        vec3 up=vec3(-SunDir.y,SunDir.x,0);
        float azimuth=atan(d.z,dot(d,up));
        float shafts=smoothstep(.59,.87,noise2(vec2(azimuth*4.7,Clock*.003+2.0)));
        col+=sunsetEdge*shafts*pow(facing,7.0)*warm*(1.0-coverage*.86)*.16;
    }
    float flash=StormFlash*(.36+.64*coverage);
    col=mix(col,vec3(.74,.80,1.0),flash*(.76-.35*depth));
    col+=vec3(.11,.13,.24)*flash*edge;
    return col;
}
vec3 hauntedCanopy(vec3 d,float h) {
    vec2 p=d.xz/(.40+h)*3.0+CameraXZ*.83+vec2(.0016,-.0011)*Clock;
    float wide=noise2(p*.61);
    float thin=noise2(ROT*p*1.64+vec2(7.1,wide*2.1));
    float strata=.56*wide+.44*thin;
    vec3 base=Horizon*(.66+.49*strata);
    vec3 veil=Horizon*vec3(.94,.99,1.07)*(.94+.09*sin(h*9.0+strata*3.0));
    return mix(base,veil,smoothstep(.0,.76,h)*.70)+vec3(.025,.035,.055)*StormFlash;
}
void main() {
    vec3 d=normalize(ray);
    float h=max(0.0,d.y);
    float horizon=smoothstep(-.06,.15,d.y);
    float e=smoothstep(.015,.96,Eternal);
    vec3 col;
    if(e>.985)col=hauntedCanopy(d,h);
    else {
        col=canopy(d,h);
        if(e>.001)col=mix(col,hauntedCanopy(d,h),e);
    }
    // An unbroken horizon: no opaque screen-coloured strip over the terrain.
    col=mix(Horizon,col,horizon);
    float alpha=smoothstep(-.17,-.015,d.y);
    fragColor=vec4(clamp(col,0.0,1.0),alpha);
}
