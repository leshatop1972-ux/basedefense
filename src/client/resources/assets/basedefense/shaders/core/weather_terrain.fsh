#version 150
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float WeatherWet;
uniform float WeatherDay;
uniform float WeatherFlash;
uniform float Cutout;
uniform float WeatherClock;
in vec4 shaded;
in vec2 atlas;
in vec3 worldNormal;
in vec3 relativePos;
in vec3 localWorld;
in float fogDistance;
in float sky;
in float waterTint;
out vec4 fragColor;
void main() {
    vec4 tex=texture(Sampler0,atlas)*shaded*ColorModulator;
    if((Cutout>0.0 && tex.a<Cutout)||(Cutout<0.0&&tex.a<.1)) discard;
    float top=max(0.0,worldNormal.y);
    float outer=smoothstep(.82,1.0,sky);
    float wet=WeatherWet*outer*(.12+.88*top);
    vec3 n=normalize(worldNormal+vec3(.0001));
    float fresnel=pow(1.0-max(0.0,dot(n,normalize(-relativePos+vec3(.0001)))),3.0);
    float rough=.76+.24*sin(localWorld.x*1.73+localWorld.z*2.41);
    vec3 reflectSky=mix(vec3(.10,.17,.28),vec3(.56,.67,.77),WeatherDay)+WeatherFlash*vec3(.28,.39,.56);
    // Diffuse dimming plus low-energy specular sky reflection. No expensive ray tracing or screen copy.
    if(Cutout>=0.0) {
        tex.rgb*=1.0-wet*.18;
        tex.rgb=mix(tex.rgb,reflectSky,wet*(.035+.21*fresnel)*rough*(.14+.86*top));
    } else {
        // Conservative water-like tint gate: other transparent surfaces keep their original shading.
        float water=top*outer*waterTint*WeatherWet;
        float waves=sin(localWorld.x*10.1+localWorld.z*5.2+WeatherClock*3.9)*sin(localWorld.z*9.2-localWorld.x*3.4-WeatherClock*3.0);
        float rings=pow(max(0.0,sin(length(fract(localWorld.xz*.9)*2.0-1.0)*29.0-WeatherClock*5.8)),7.0);
        tex.rgb=mix(tex.rgb,reflectSky,water*(.045+.20*fresnel+.026*waves+.045*rings));
    }
    float fade=smoothstep(FogStart,max(FogEnd,FogStart+.01),fogDistance)*FogColor.a;
    fragColor=vec4(mix(tex.rgb,FogColor.rgb,fade),tex.a);
}
