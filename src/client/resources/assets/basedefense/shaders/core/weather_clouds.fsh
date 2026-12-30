#version 150
// True volume integration in world space, rendered into a reduced-resolution RGBA target.
// RGB is premultiplied accumulated radiance, A is extinction.
in vec3 ray;
out vec4 fragColor;
uniform sampler2D Sampler0;
uniform vec3 CameraOrigin;
uniform vec2 CloudOffset;
uniform vec3 SunDir;
uniform float Rain;
uniform float Day;
uniform float Twilight;
uniform float StormViolet;
uniform float StormFlash;
uniform float Detail;
uniform float Eternal;
uniform vec3 Horizon;

// 32 periodic volume slices; padded borders keep hardware bilinear fetches inside each tile.
vec3 sliceNoise(vec2 xy,float slice) {
    vec2 tile=vec2(mod(slice,8.0),floor(slice/8.0));
    vec2 uv=(tile*34.0+vec2(1.5)+xy*32.0)/vec2(272.0,136.0);
    return texture(Sampler0,uv).rgb;
}
vec3 volume(vec3 p) {
    vec3 f=fract(p);
    float z=f.z*32.0;
    return mix(sliceNoise(f.xy,floor(z)),sliceNoise(f.xy,mod(floor(z)+1.0,32.0)),fract(z));
}
float cloudBase(float storm) {return mix(145.0,116.0,storm);}
float cloudTop(float storm) {return mix(268.0,302.0,storm);}

float density(vec3 p,float base,float top,float storm,float overcast,bool fine) {
    float h=(p.y-base)/(top-base);
    if(h<=0.0||h>=1.0)return 0.0;
    vec3 q=p+vec3(CloudOffset.x,0.0,CloudOffset.y);
    // The weather field lays out large, separated banks. Three-dimensional cellular noise
    // defines the towers, changing cross-section with height instead of extruding a 2D mask.
    vec3 weather=volume(vec3(q.x/1024.0,.37,q.z/1024.0));
    float bank=mix(weather.r,weather.g,.24);
    float loft=smoothstep(.36,.72,bank);
    float ceiling=mix(.50,1.0,loft);
    ceiling=mix(ceiling,1.0,overcast*.65);
    float floorHeight=mix(.015,.15,smoothstep(.31,.69,weather.g));
    float profile=smoothstep(floorHeight,floorHeight+.18,h)*(1.0-smoothstep(ceiling*.63,ceiling,h));
    if(profile<.002)return 0.0;
    vec3 shape=volume(q/vec3(384.0,244.0,384.0)+vec3(.17,.12,.41));
    float field=.37*bank+.44*shape.g+.19*shape.r;
    float threshold=mix(.455,.405,overcast)+.085*(1.0-profile);
    float mass=max(0.0,(field-threshold)*mix(5.6,4.6,overcast))*profile;
    if(mass<=.004)return 0.0;
    if(fine) {
        vec3 detail=volume(q/64.0+vec3(.37,.19,.23));
        mass-=mix(.24,.16,overcast)*(1.0-detail.b)*(1.0-clamp(mass,0.0,1.0))*(1.0+.6*h);
        mass*=mix(.48,1.48,detail.g);
        if(Detail>1.5 && mass>.02 && mass<.60) {
            float fluff=volume(q/32.0+vec3(.13,.51,.73)).b;
            mass=max(0.0,mass-(1.0-fluff)*.09*(1.0-mass));
        }
    }
    return clamp(mass,0.0,1.0);
}

void main() {
    vec3 d=normalize(ray);
    float overcast=smoothstep(.025,.91,Rain);
    float storm=smoothstep(.58,1.0,Rain);
    float base=cloudBase(storm),top=cloudTop(storm);
    // At any altitude, clip against the actual cloud slab. No angular projection
    // or below-horizon extension of pixels. Horizontal rays within the slab are valid.
    float nearT=0.0,farT=1550.0;
    if(abs(d.y)<.0001) {
        if(CameraOrigin.y<=base||CameraOrigin.y>=top){fragColor=vec4(0);return;}
    } else {
        float a=(base-CameraOrigin.y)/d.y,b=(top-CameraOrigin.y)/d.y;
        nearT=max(0.0,min(a,b));farT=min(farT,max(a,b));
    }
    if(farT<=nearT){fragColor=vec4(0);return;}
    float span=farT-nearT;
    float maxSteps=Detail>1.5?44.0:20.0;
    int steps=int(clamp(ceil(span/(Detail>1.5?7.0:13.0)),8.0,maxSteps));
    float bias=.78*(1.0-smoothstep(0.0,220.0,nearT));
    vec3 sun=normalize(SunDir);
    float night=1.0-smoothstep(-.32,.04,sun.y);
    vec3 lamp=normalize(mix(vec3(sun.x,max(.08,sun.y),sun.z),-sun,night));
    lamp.y=max(.12,lamp.y);lamp=normalize(lamp);
    float forward=pow(max(0.0,dot(d,lamp)),9.0);
    float twilight=Twilight*(1.0-.82*Rain);
    float dawn=smoothstep(-.4,.4,sun.x);
    vec3 peach=mix(vec3(1.0,.49,.28),vec3(1.0,.74,.52),dawn);
    vec3 ambient=mix(vec3(.043,.063,.116),vec3(.43,.51,.62),Day);
    ambient=mix(ambient,mix(vec3(.052,.065,.106),vec3(.23,.27,.34),Day),overcast*.82);
    ambient=mix(ambient,mix(vec3(.29,.18,.28),vec3(.38,.36,.47),dawn),twilight*.75);
    ambient=mix(ambient,mix(vec3(.10,.065,.17),vec3(.25,.18,.34),Day),StormViolet*.57);
    vec3 direct=mix(vec3(.12,.17,.27),vec3(.98,.97,.90),Day);
    direct=mix(direct,peach,twilight*.86);
    direct*=mix(1.0,.58,overcast);
    float trans=1.0;
    vec3 light=vec3(0);
    for(int i=0;i<44;i++) {
        if(i>=steps||trans<.012)break;
        float a=float(i)/float(steps),b=float(i+1)/float(steps);
        a=mix(a,a*a,bias);b=mix(b,b*b,bias);
        float stride=(b-a)*span;
        float t=nearT+(a+b)*.5*span;
        vec3 p=CameraOrigin+d*t;
        float den=density(p,base,top,storm,overcast,true);
        // Smooth extinction when the finite volume ends, including grazing rays.
        den*=1.0-smoothstep(930.0,1550.0,t);
        if(den<.003)continue;
        float s1=density(p+lamp*14.0,base,top,storm,overcast,false);
        float s2=density(p+lamp*51.0,base,top,storm,overcast,false);
        float shadow=exp(-s1*2.2-s2*3.4);
        float ht=clamp((p.y-base)/(top-base),0.0,1.0);
        // Multiple scattering approximation raises shadow detail without a painted rim.
        float diffuse=.14+.18*ht+.68*shadow;
        vec3 scatter=ambient*(.68+.32*ht)*(.66+.34*shadow)+direct*diffuse*(.62+.40*forward);
        scatter+=direct*forward*shadow*.16;
        scatter=mix(scatter,vec3(.83,.88,1.0),StormFlash*(.24+.42*shadow));
        // Aerial perspective attenuates distant contrast rather than flattening near clouds.
        scatter=mix(scatter,Horizon,smoothstep(450.0,1550.0,t)*.78);
        float alpha=1.0-exp(-den*stride*mix(.066,.095,overcast));
        light+=trans*alpha*clamp(scatter,0.0,1.0);
        trans*=1.0-alpha;
    }
    float fade=(1.0-smoothstep(.55,.96,Eternal))*(1.0-smoothstep(980.0,1550.0,nearT));
    fragColor=vec4(light*fade,(1.0-trans)*fade);
}
