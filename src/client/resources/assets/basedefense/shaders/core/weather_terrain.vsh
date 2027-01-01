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
uniform vec3 WeatherOrigin;
uniform vec3 CloudOrigin;
out vec4 shaded;
out vec2 atlas;
out vec3 worldNormal;
out vec3 relativePos;
out vec3 localWorld;
out vec3 cloudWorld;
out float blockLight;
out float fogDistance;
out float sky;
out float waterTint;
void main() {
    vec3 p=Position+ChunkOffset;
    vec3 wp=p+WeatherOrigin;
    sky=clamp(float(UV2.y)/240.0,0.0,1.0);
    blockLight=clamp(float(UV2.x)/240.0,0.0,1.0);
    cloudWorld=p+CloudOrigin;
    waterTint=smoothstep(.04,.22,max(Color.b,Color.g)-Color.r);
    // Static world vertices: no grass overlays, plants, foliage or geometry may slide.
    vec4 view=ModelViewMat*vec4(p,1.0);
    gl_Position=ProjMat*view;
    vec3 sphere=view.xyz;
    fogDistance=FogShape==0?length(sphere):max(length(p.xz),abs(p.y));
    shaded=Color*texelFetch(Sampler2,clamp(UV2/16,ivec2(0),ivec2(15)),0);
    atlas=UV0; worldNormal=Normal;relativePos=p;localWorld=wp;
}
