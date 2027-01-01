#version 150
in vec3 ray;
out vec4 fragColor;
uniform float Rain;
uniform float Snow;
uniform float Day;
uniform float StormFlash;
uniform float Clock;
uniform vec2 CameraXZ;
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform float CameraHeight;
uniform float Aurora;
uniform float Anomaly;
uniform float AnomalyKind;
uniform vec2 TargetSize;
uniform float CloudLayer;
uniform vec3 Horizon;
uniform float Eternal;
uniform vec3 SunDir;
uniform float Twilight;
uniform float StormViolet;
uniform float MoonPhase;


float hash(vec2 p) {
    p=fract(p*vec2(.1031,.11369));p+=dot(p,p.yx+33.33);
    return fract((p.x+p.y)*p.x);
}
float noise2(vec2 p) {
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);
}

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
    sky=mix(sky,mix(vec3(.045,.065,.10),vec3(.54,.62,.72),Day),Snow*.68);
    return sky;
}
vec3 fogSlice(vec2 xy,float slice) {
    vec2 tile=vec2(mod(slice,8.0),floor(slice/8.0));
    return texture(Sampler1,(tile*50.0+vec2(1.5)+xy*48.0)/vec2(400.0,300.0)).rgb;
}
vec3 fogNoise(vec3 p) {
    vec3 f=fract(p);
    float z=f.z*48.0;
    return mix(fogSlice(f.xy,floor(z)),fogSlice(f.xy,mod(floor(z)+1.0,48.0)),fract(z));
}
vec3 hauntedCanopy(vec3 d,float h) {
    // Layered actual 3D noise along the sky ray, not an angular 2D canopy.
    vec3 origin=vec3(CameraXZ.x*450.0,CameraHeight,CameraXZ.y*450.0);
    vec3 drift=vec3(Clock*(4.0/12000.0),Clock*(1.0/12000.0),-Clock*(3.0/12000.0));
    vec3 accumulated=vec3(0);
    float trans=1.0;
    for(int i=0;i<8;i++){
        float t=9.0+float(i)*12.0;
        vec3 p=origin+d*t;
        vec3 broad=fogNoise(p/vec3(64.0,36.0,64.0)+drift);
        vec3 fine=fogNoise(p/vec3(24.0,18.0,24.0)+drift*2.0+vec3(.17,.31,.08));
        float n=smoothstep(.30,.73,.60*broad.g+.22*broad.r+.18*fine.g);
        float a=.12+.34*n;
        vec3 shade=Horizon*mix(vec3(.44,.52,.65),vec3(1.29,1.32,1.34),n);
        accumulated+=trans*a*shade;
        trans*=1.0-a;
    }
    vec3 veil=accumulated+trans*Horizon;
    return mix(Horizon,veil,smoothstep(.02,.35,h))+vec3(.025,.035,.055)*StormFlash;
}
// A set of softly folded, tall curtains on the northern horizon. Layers have
// individual depths, changing folds and height-dependent atmospheric emission.
vec3 polarLights(vec3 d) {
    if(d.z>=-.08||d.y<.015||Aurora<.001)return vec3(0);
    vec3 sum=vec3(0);
    float time=Clock*.0125663706;
    for(int i=0;i<3;i++){
        float k=float(i);
        float distance=580.0+k*270.0;
        vec3 p=d*(-distance/d.z);
        float x=p.x;
        float offset=sin(x*.0045+k*1.7+time)*48.0+sin(x*.012-time+k)*18.0;
        float bottom=104.0+k*29.0+offset+35.0*sin(x*.002+1.6*k);
        float height=250.0+70.0*sin(x*.005+time*.5+k);
        float h=(p.y-bottom)/height;
        float vertical=exp(-max(0.0,h)*2.65)*smoothstep(-.075,.055,h)*(1.0-smoothstep(.70,1.08,h));
        float folds=.24+.76*noise2(vec2(x*.016+k*42.0+sin(time*.5)*1.1,2.4+k*.7));
        float fine=.58+.42*noise2(vec2(x*.084-sin(time*.5)*.8,k*31.0));
        float arch=1.0-smoothstep(distance*.85,distance*1.95,abs(x));
        float ripple=.70+.30*sin(x*.009+k+time+sin(x*.021)*.6);
        vec3 lower=mix(vec3(.13,.74,.36),vec3(.11,.62,.65),.5+.5*sin(x*.006+k+time*.5));
        vec3 color=mix(lower,vec3(.49,.29,.68),smoothstep(.26,.86,h)*.70);
        sum+=color*vertical*folds*fine*arch*ripple*(i==0?.84:.43);
    }
    return sum*Aurora*smoothstep(.015,.13,d.y);
}
vec3 strangeAir(vec3 d) {
    if(Anomaly<.001)return vec3(0);
    // Faint, localized atmospheric airglow, rather than a full-screen purple filter.
    vec3 p=d*vec3(2.6,1.7,2.6)+vec3(sin(Clock*.000523599)*.85,0,cos(Clock*.000523599)*.85);
    float n=fogNoise(p*.57+vec3(.6,.11,.73)).g;
    float n2=fogNoise(p*1.28+vec3(.39,.17,.4)).r;
    float band=smoothstep(.28,.76,n*.72+n2*.28)*smoothstep(.02,.31,d.y)*(1.0-smoothstep(.72,1.0,d.y));
    vec3 quiet=mix(vec3(.036,.090,.105),vec3(.12,.066,.15),n)*band;
    // The second anomaly is a slow pearlescent, irregular sky glow (no flash).
    float swirls=smoothstep(.35,.76,n2*.62+n*.38);
    vec3 shimmer=mix(vec3(.075,.052,.13),vec3(.12,.17,.19),swirls)*band*1.35;
    return mix(quiet,shimmer,AnomalyKind)*Anomaly;
}
void main() {
    vec3 d=normalize(ray);
    float h=max(0.0,d.y);
    float horizon=smoothstep(-.06,.15,d.y);
    float e=smoothstep(.015,.96,Eternal);
    if(e>=1.0){
        fragColor=vec4(clamp(mix(Horizon,hauntedCanopy(d,h),horizon),0.0,1.0),1.0);
        return; // Cloud layer is already suppressed at this density.
    }
    float dawn=smoothstep(-.4,.4,SunDir.x);
    float storm=smoothstep(.62,1.0,Rain);
    vec3 col=celestial(d,h,atmosphere(d,h,dawn,storm));
    col+=polarLights(d)*(1.0-Rain)*(1.0-Eternal);
    col+=strangeAir(d)*(1.0-Eternal);
    col=mix(col,vec3(.74,.80,1.0),StormFlash*.48);
    if(e>.001)col=mix(col,hauntedCanopy(d,h),e);
    col=mix(Horizon,col,horizon);
    // Premultiplied cloud radiance from the real 3D volume, not a projected sky pattern.
    if(CloudLayer>.5) {
        vec4 clouds=texture(Sampler0,gl_FragCoord.xy/TargetSize);
        col=col*(1.0-clouds.a)+clouds.rgb;
    }
    fragColor=vec4(clamp(col,0.0,1.0),1.0);
}
