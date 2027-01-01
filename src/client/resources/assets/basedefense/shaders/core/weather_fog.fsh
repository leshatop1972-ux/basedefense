#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1; // local block-light atlas
uniform sampler2D Sampler2; // periodic 3D noise atlas
uniform vec3 LightOrigin;
uniform float HasLightVolume;
uniform float Dungeon;
uniform float Scattering;
uniform vec3 SunDir;
uniform float Daylight;
uniform float Twilight;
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
float weatherDensity(vec3 p) {
    vec2 drift=FogDrift+vec2(Clock*.014,-Clock*.009);
    vec2 horizontal=p.xz*.083+drift;
    // Smooth broad pockets, with low curling ribbons instead of screen-locked noise.
    float broad=noise2(horizontal+vec2(p.y*.047,-p.y*.031));
    float ribbon=noise2(horizontal*.51+vec2(p.y*.086,-p.y*.074)+vec2(24.1,6.7));
    float n=.60+.57*broad+.18*ribbon;
    if(Detail>1.5)n+=.18*noise2(horizontal*2.13+vec2(p.y*.1,9.2))-.09;
    return n;
}
// The same padded volume atlas used by the clouds, sampled in world-space.
vec3 sliceNoise(vec2 xy,float slice) {
    vec2 tile=vec2(mod(slice,8.0),floor(slice/8.0));
    return texture(Sampler2,(tile*50.0+vec2(1.5)+xy*48.0)/vec2(400.0,300.0)).rgb;
}
vec3 noiseVolume(vec3 p) {
    vec3 f=fract(p);
    float z=f.z*48.0;
    return mix(sliceNoise(f.xy,floor(z)),sliceNoise(f.xy,mod(floor(z)+1.0,48.0)),fract(z));
}
vec4 lightField(vec3 local) {
    if(HasLightVolume<.5)return vec4(0);
    vec3 g=(local-LightOrigin)*.5;
    vec3 limit=vec3(12.0,8.0,12.0);
    if(any(lessThan(g,vec3(0.0)))||any(greaterThan(g,limit)))return vec4(0);
    float z=floor(g.z);
    vec2 a=(vec2(g.x,g.y+9.0*z)+.5)/vec2(13.0,117.0);
    vec2 b=(vec2(g.x,g.y+9.0*min(z+1.0,12.0))+.5)/vec2(13.0,117.0);
    vec3 level=mix(texture(Sampler1,a).rgb,texture(Sampler1,b).rgb,fract(g.z));
    vec3 edge=min(g,limit-g);
    return vec4(level,smoothstep(0.0,1.3,min(edge.x,min(edge.y,edge.z))));
}
float blockLight(vec3 local) {
    if(HasLightVolume<.5)return LocalLight*.38*exp(-length(local)*.45);
    vec4 f=lightField(local);
    return f.r*f.a;
}
float eventDensity(vec3 world) {
    // Continuous slow billows, long horizontal banks and vertically layered curling detail.
    // The drift cycles at the same clock wrap; X/Z periods divide the wrapped camera origin.
    vec3 drift=vec3(Clock*(4.0/12000.0),Clock*(1.0/12000.0),-Clock*(3.0/12000.0));
    vec3 broad=noiseVolume(world/vec3(32.0,10.0,32.0)+drift);
    vec3 fine=noiseVolume(world/vec3(8.0,4.0,8.0)+drift*2.0+vec3(broad.r*.20,.17,broad.g*.20));
    float billow=smoothstep(.30,.73,.62*broad.g+.38*broad.r);
    float veil=smoothstep(.28,.76,.58*fine.g+.42*fine.b);
    return .29+1.37*billow+.52*veil;
}
vec4 eternalVolume(vec3 ray,float dist) {
    if(dist>=Visibility||dist<.55)return vec4(0);
    // The vanilla distance pass already closes the scene at Visibility. Integrate
    // only up to that boundary, and fade to the same horizon beyond it (no phantom silhouettes).
    float travel=min(dist,Visibility*1.04);
    int steps=Detail>1.5?18:10;
    float stride=travel/float(steps);
    float phase=.5+.36*(fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5);
    float trans=1.0;
    vec3 accumulated=vec3(0);
    for(int i=0;i<18;i++) {
        if(i>=steps||trans<.025)break;
        float t=(float(i)+phase)*stride;
        vec3 local=ray*t;
        if(t<=.40)continue;
        float den=eventDensity(CameraOrigin+local);
        float nearFade=smoothstep(.40,2.40,t);
        float optical=den*stride*.77/max(Visibility,2.0)*nearFade;
        float a=1.0-exp(-optical);
        // Torch glow is local scattered block light, not a screen-wide brightness multiplier.
        float lamp=pow(clamp(blockLight(local),0.0,1.0),2.6);
        vec3 cold=MistColor*(.70+.35*den)*vec3(.94,1.0,1.045);
        float luminance=dot(MistColor,vec3(.299,.587,.114));
        vec3 warm=vec3(.82,.48,.19)*(.32+.68*luminance);
        vec3 scatter=mix(cold,warm,lamp*.66)+vec3(.10,.055,.014)*lamp;
        scatter+=vec3(.075,.105,.15)*Flash*Exposure;
        accumulated+=trans*a*clamp(scatter,0.0,1.0);
        trans*=1.0-a;
    }
    float alpha=1.0-trans;
    vec3 col=alpha>.0001?accumulated/alpha:MistColor;
    // Keep detail and warm glows in the actual visible corridor, not on fully fogged geometry.
    float boundary=1.0-smoothstep(Visibility*.79,Visibility,dist);
    float finish=smoothstep(.55,2.15,dist);
    return vec4(col,min(alpha,.54)*finish*boundary);
}
// A short, depth-clipped integral of illuminated air. The shaft signal comes
// from real sampled skylight gradients and occupied blocks, not angular masks.
vec4 lightVolume(vec3 ray,float dist) {
    if((Scattering<.01&&Dungeon<.01)||dist<.65)return vec4(0);
    float travel=min(dist,26.0);
    int steps=Detail>1.5?14:8;
    float stride=travel/float(steps);
    float trans=1.0;vec3 sum=vec3(0);
    vec3 sun=normalize(SunDir+vec3(.00001));
    float phase=.52+.48*pow(max(0.0,dot(ray,sun)),6.0);
    for(int i=0;i<14;i++){
        if(i>=steps)break;
        vec3 pos=ray*(float(i)+.5)*stride;
        vec4 field=lightField(pos);
        // Outside the atlas only cave dust contributes. Keep all steps for dust.
        if(Dungeon<=.01 && field.a==0.0)continue;
        float lamp=pow(field.r,2.2)*field.a*(1.0-field.b*.8)*Scattering;
        float beam=0.0;
        if(Daylight>.06&&field.g>.45&&field.a>.01&&Scattering>.01&&sun.y>.04){
            vec4 side=lightField(pos+vec3(0,-1.7,2.3));
            vec4 other=lightField(pos+vec3(0,-.8,-2.3));
            float shade=min(mix(field.g,side.g,side.a),mix(field.g,other.g,other.a));
            float contrast=smoothstep(.06,.43,field.g-shade);
            if(contrast>0.0 && field.b<1.0){
                vec4 toward=lightField(pos+sun*4.0);
                beam=pow(field.g,4.0)*contrast*(1.0-field.b)*(1.0-toward.b*toward.a)*field.a*Daylight*phase;
            }
        }
        // Thin subterranean dust/haze, dark enough not to make unlit caves glow.
        float dust=0.0;
        if(Dungeon>.01)dust=Dungeon*.0037*(.62+.54*eventDensity(CameraOrigin+pos));
        float w=lamp*.032*(1.0-.54*Daylight),b=beam*.049;
        if(w+b+dust==0.0)continue;
        float optical=(w+b+dust)*stride*smoothstep(.5,2.0,length(pos));
        float a=1.0-exp(-optical);
        vec3 torch=vec3(.83,.51,.22)*(.66+.24*Dungeon);
        vec3 daylight=mix(vec3(.81,.85,.85),vec3(.93,.68,.39),Twilight*.75);
        vec3 dustColor=MistColor*vec3(.88,.96,1.04);
        vec3 scatter=(torch*w+daylight*b+dustColor*dust)/max(.00001,w+b+dust);
        sum+=trans*a*scatter;trans*=1.0-a;
    }
    float alpha=1.0-trans;
    return vec4(alpha>.0001?sum/alpha:vec3(0),min(alpha,.19));
}
vec4 overLayer(vec4 a,vec4 b){
    float alpha=a.a+(1.0-a.a)*b.a;
    vec3 premult=a.rgb*a.a+(1.0-a.a)*b.rgb*b.a;
    return vec4(alpha>.0001?premult/alpha:vec3(0),alpha);
}
void main() {
    float depth=texture(Sampler0,uv).r;
    if(depth>=.999999){fragColor=vec4(0);return;}
    vec4 v=InverseProjection*vec4(uv*2.0-1.0,depth*2.0-1.0,1.0);
    vec3 view=v.xyz/max(abs(v.w),.00001);
    float dist=length(view);
    if(dist<.35){fragColor=vec4(0);return;}
    vec3 ray=normalize((InverseView*vec4(view,0)).xyz);
    if(Eternal>.999){fragColor=eternalVolume(ray,dist);return;}
    // During clear weather overLayer discards the zero-alpha weather color.
    vec4 weather=vec4(0);
    bool lighting=Scattering>.01||Dungeon>.01;
    if(!lighting || Weather!=0.0 || SnowStorm!=0.0){
        float travel=min(dist,160.0);
        float n=weatherDensity(CameraOrigin+ray*travel*.27);
        if(Detail>1.5)n=.56*n+.44*weatherDensity(CameraOrigin+ray*travel*.72);
        float height=clamp(.82-ray.y*.45,.42,1.18);
        float optical=travel*.00155*Weather*Weather*height*n*(.30+.70*Exposure);
        optical+=travel*.0095*SnowStorm*n*height*Exposure;
        float alpha=min(1.0-exp(-optical),mix(.20,.44,SnowStorm))*smoothstep(.35,2.0,dist);
        vec3 col=MistColor*(.91+.13*n)+vec3(.14,.20,.30)*Flash*Exposure;
        weather=vec4(clamp(col,0.0,1.0),alpha);
    }
    if(lighting)weather=overLayer(lightVolume(ray,dist),weather);
    if(Eternal<.001){fragColor=weather;return;}
    vec4 eventFog=eternalVolume(ray,dist);
    // Mix premultiplied contributions during the event fade, then return straight alpha.
    float a=mix(weather.a,eventFog.a,Eternal);
    vec3 rgb=mix(weather.rgb*weather.a,eventFog.rgb*eventFog.a,Eternal);
    fragColor=vec4(a>.0001?rgb/a:MistColor,a);
}
