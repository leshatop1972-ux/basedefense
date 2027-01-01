#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec2 CloudOffset;
uniform float CloudRain;
uniform float ShadowStrength;
uniform float ShadowDetail;
uniform vec4 ColorModulator;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float WeatherWet;
uniform float WeatherRain;
uniform float WeatherDay;
uniform float WeatherFlash;
uniform float Cutout;
uniform vec4 SurfaceOrigin; // Grain XY, ring-grid ZW
uniform vec3 WaterPhase;
uniform vec3 SunDir;
uniform float Twilight;
uniform float StormViolet;
in vec4 shaded;
in vec2 atlas;
in vec3 worldNormal;
in vec3 relativePos;
in vec3 cloudWorld;
in float blockLight;
in float fogDistance;
in float sky;
in float waterTint;
out vec4 fragColor;
float hash2(vec2 p){p=fract(mod(p,4096.0)*vec2(.1031,.11369));p+=dot(p,p.yx+33.33);return fract((p.x+p.y)*p.x);}
float roughness(vec2 p){
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash2(i),hash2(i+vec2(1,0)),f.x),mix(hash2(i+vec2(0,1)),hash2(i+1.0),f.x),f.y);
}
float fresnel3(float x){x=1.0-clamp(x,0.0,1.0);return x*x*x;}
vec3 canopyReflection(vec3 ray) {
    float storm=smoothstep(.57,.95,WeatherRain);
    vec3 horizon=mix(vec3(.10,.16,.25),vec3(.65,.74,.82),WeatherDay);
    vec3 zenith=mix(vec3(.042,.075,.14),vec3(.29,.43,.60),WeatherDay);
    vec3 col=mix(horizon,zenith,smoothstep(0.0,1.0,ray.y));
    float dawn=smoothstep(-.4,.4,SunDir.x);
    vec3 gold=mix(vec3(.89,.40,.27),vec3(.96,.74,.56),dawn);
    col=mix(col,gold,Twilight*(1.0-WeatherRain*.83)*(.26+.40*(1.0-clamp(ray.y,0.0,1.0))));
    col=mix(col,col*vec3(.68,.73,.83),storm*.56);
    col=mix(col,col*vec3(1.08,.87,1.18),StormViolet*.48);
    return col+WeatherFlash*vec3(.24,.37,.58);
}
vec3 shadowSlice(vec2 xy,float z){
    vec2 tile=vec2(mod(z,8.0),floor(z/8.0));
    return texture(Sampler1,(tile*50.0+vec2(1.5)+xy*48.0)/vec2(400.0,300.0)).rgb;
}
vec3 shadowVolume(vec3 p){
    vec3 f=fract(p);float z=f.z*48.0;
    return mix(shadowSlice(f.xy,floor(z)),shadowSlice(f.xy,mod(floor(z)+1.0,48.0)),fract(z));
}
float projectedCloud(vec3 p,float h,float overcast){
    // Identical coarse bank and 3D shape to the sky clouds, softened across the ground.
    float t=(h-p.y)/max(.10,SunDir.y);
    if(t<0.0||t>1550.0)return 0.0;
    vec3 q=p+SunDir*t+vec3(CloudOffset.x,0,CloudOffset.y);
    vec3 bank=shadowVolume(vec3(q.x/1024.0,.37,q.z/1024.0));
    vec3 shape=shadowVolume(q/vec3(384.0,244.0,384.0)+vec3(.17,.12,.41));
    float field=.32*mix(bank.r,bank.g,.24)+.50*shape.g+.18*shape.r;
    return smoothstep(mix(.49,.38,overcast),mix(.61,.53,overcast),field)*smoothstep(0.0,12.0,t)*(1.0-smoothstep(1050.0,1550.0,t));
}
void main() {
    vec4 raw=texture(Sampler0,atlas);
    vec4 tex=raw*shaded*ColorModulator;
    if((Cutout>0.0 && tex.a<Cutout)||(Cutout<0.0&&tex.a<.1)) discard;
    float fade=smoothstep(FogStart,max(FogEnd,FogStart+.01),fogDistance)*FogColor.a;
    if(fade==1.0){fragColor=vec4(FogColor.rgb,tex.a);return;}
    float top=max(0.0,worldNormal.y);
    float outer=smoothstep(.79,1.0,sky);
    float wet=WeatherWet*outer*(.035+.965*top);
    // Skip surface work for dry, unlit interiors and mostly vertical walls.
    if((Cutout>=0.0&&wet>.006)||(Cutout<0.0&&waterTint*top*outer>.06)) {
        vec3 n=normalize(worldNormal+vec3(.0001));
        vec3 v=normalize(-relativePos+vec3(.0001));
        if(Cutout>=0.0) {
            // Texture luminance retains material detail; weather does not paint a flat blue layer.
            float lum=dot(raw.rgb,vec3(.299,.587,.114));
            float pores=.83+.17*roughness(relativePos.xz*1.7+SurfaceOrigin.xy);
            float gloss=wet*(.40+.60*top)*mix(.66,1.0,lum)*pores;
            vec3 reflected=reflect(-v,n);
            float f=fresnel3(dot(n,v));
            float solar=max(0.0,dot(reflected,SunDir));solar*=solar;solar*=solar;solar*=solar;
            tex.rgb*=1.0-wet*(.10+.11*(1.0-lum));
            vec3 reflection=canopyReflection(reflected);
            tex.rgb=mix(tex.rgb,reflection,gloss*(.035+.17*f));
            tex.rgb+=reflection*solar*gloss*.06*WeatherDay*(1.0-.75*WeatherRain);
        } else {
            float water=top*outer*waterTint;
            float strength=mix(.58,1.0,WeatherWet);
            float a=relativePos.x*8.7+relativePos.z*4.6+WaterPhase.x;
            float b=relativePos.z*7.2-relativePos.x*3.1+WaterPhase.y;
            float rip=WeatherRain*.028;
            n=normalize(n+vec3(cos(a)*(.022+rip),0.0,cos(b)*(.018+rip)));
            vec3 reflection=canopyReflection(reflect(-v,n));
            float f=fresnel3(dot(n,v));
            float waves=sin(a)*sin(b);
            float ring=abs(sin(length(fract(relativePos.xz*.79+SurfaceOrigin.zw)*2.0-1.0)*21.0-WaterPhase.z));
            ring=smoothstep(.91,1.0,ring)*WeatherRain;
            vec3 reflected=reflect(-v,n);
            float sun=max(0.0,dot(reflected,SunDir));sun*=sun;sun*=sun;sun*=sun;sun*=sun;sun*=sun;
            float gleam=sun*WeatherDay;
            tex.rgb=mix(tex.rgb,reflection,water*strength*(.045+.23*f+.019*waves+.06*ring));
            tex.rgb+=reflection*gleam*water*.11*(1.0-.90*WeatherRain);
        }
    }
    if(ShadowStrength>.002&&sky>.44&&cloudWorld.y<302.0){
        float overcast=smoothstep(.025,.91,CloudRain);
        float storm=smoothstep(.58,1.0,CloudRain);
        float base=mix(145.0,116.0,storm),ceiling=mix(268.0,302.0,storm);
        float a=projectedCloud(cloudWorld,mix(base,ceiling,.36),overcast);
        if(ShadowDetail>1.5)a=.64*a+.36*projectedCloud(cloudWorld,mix(base,ceiling,.62),overcast);
        float skyInfluence=smoothstep(.44,.94,sky)*(1.0-blockLight*.72);
        tex.rgb*=1.0-ShadowStrength*a*skyInfluence;
    }
    fragColor=vec4(mix(tex.rgb,FogColor.rgb,fade),tex.a);
}
