#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform vec2 WeatherWind;
uniform vec3 WeatherOrigin;
uniform float WeatherClock;
uniform float Cutout;
out vec4 shaded;
out vec2 atlas;
out vec3 worldNormal;
out vec3 relativePos;
out vec3 localWorld;
out float fogDistance;
out float sky;
out float waterTint;
void main() {
    vec3 p=Position+ChunkOffset;
    vec3 wp=p+WeatherOrigin;
    sky=clamp(float(UV2.y)/240.0,0.0,1.0);
    waterTint=smoothstep(.04,.22,max(Color.b,Color.g)-Color.r);
    // Only green-tinted cutouts bend; solid grass blocks and non-tinted props remain rigid.
    // Coherent wind phase in world coordinates keeps shared leaf vertices aligned.
    // Most vertices are opaque terrain: avoid the trigonometry entirely on those layers.
    if(Cutout>.01 && dot(WeatherWind,WeatherWind)>.0003) {
        float botanical=smoothstep(.015,.12,Color.g-max(Color.r,Color.b));
        if(botanical>.001 && sky>.01) {
            float wave=sin(dot(wp.xz,vec2(.13499,.18408))+WeatherClock*2.65);
            float gust=sin(dot(wp.xz,vec2(-.04755,.05216))+WeatherClock*1.10);
            float bend=botanical*sky*(smoothstep(.01,.23,Cutout)*(.07+.040*wave+.025*gust)+.035*(.55+.45*wave));
            p.xz+=WeatherWind*bend;
            p.y-=length(WeatherWind)*bend*.17*abs(wave);
        }
    }
    vec4 view=ModelViewMat*vec4(p,1.0);
    gl_Position=ProjMat*view;
    vec3 sphere=view.xyz;
    fogDistance=FogShape==0?length(sphere):max(length(p.xz),abs(p.y));
    shaded=Color*texelFetch(Sampler2,clamp(UV2/16,ivec2(0),ivec2(15)),0);
    atlas=UV0; worldNormal=Normal;relativePos=p;localWorld=wp;
}
