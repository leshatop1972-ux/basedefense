import com.lesha_top1972.basedefense.client.atmosphere.AmbientProfile;
import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.lesha_top1972.basedefense.weather.WeatherModel.Mode;
import com.lesha_top1972.basedefense.weather.PuddleField;
import com.lesha_top1972.basedefense.weather.SkyPalette;
import com.lesha_top1972.basedefense.client.fog.FogProfile;
public class WeatherCheck {
    private static void check(boolean b,String m) { if(!b) throw new AssertionError(m); }
    private static boolean covered(int x,int z,float wet) {
        var p=PuddleField.at(x,z);
        return p!=null && wet>p.threshold() && PuddleField.Patch.edge(p.u(x+.5,z+.5),p.v(x+.5,z+.5),p.fill(wet))>0;
    }
    public static void main(String[] args) {
        check(WeatherModel.wrap(-4096.25,4096)==4095.75,"negative world coordinates");
        check(WeatherModel.wrap(8192.25,4096)==.25,"positive world coordinates");
        check(WeatherModel.cloudShadow(.9f,0,0,2)==.24f,"unchanged cinematic shadow");
        check(WeatherModel.cloudShadow(.9f,0,.48f,2)==0,"no cloud shadow in dense event");
        float prev=WeatherModel.cloudShadow(.9f,0,0,2);
        for(int i=1;i<=1000;i++){
            float shadow=WeatherModel.cloudShadow(.9f,0,i/1000f,2);
            check(shadow<=prev&&prev-shadow<.001f,"continuous shadow onset");
            prev=shadow;
        }
        check(WeatherModel.haze(.10f)==0&&Math.abs(WeatherModel.haze(.16f)-.16f)<.00001f,"haze fade");
        check(WeatherModel.rainTarget(Mode.AUTO,false,false,true,1000)==0,"clear");
        check(WeatherModel.rainTarget(Mode.AUTO,true,true,true,30)<.12,"overcast");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,120)==.13f,"drizzle");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,400)==.58f,"rain");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,650)==.87f,"heavy");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,false,650)==.58f,"ordinary rain");
        check(WeatherModel.rainTarget(Mode.AUTO,true,true,false,650)==1,"storm");
        check(WeatherModel.rainTarget(Mode.STORM,false,false,false,0)==1,"manual");
        check(WeatherModel.forcedSnow(Mode.SNOW)&&WeatherModel.forcedSnow(Mode.BLIZZARD)&&!WeatherModel.forcedSnow(Mode.AUTO),"snow command flag");
        check(WeatherModel.rainTarget(Mode.SNOW,true,false,false,0)==.58f&&WeatherModel.rainTarget(Mode.BLIZZARD,true,false,false,0)==1,"snow stages");
        check(WeatherModel.blizzard(.58f)==0&&WeatherModel.blizzard(.87f)>.8&&WeatherModel.blizzard(1)==1,"natural winter front");
        check(WeatherModel.snowSlow(.58f,1,1)==0,"ordinary snow speed");
        check(WeatherModel.snowSlow(1,1,1)==.36&&WeatherModel.snowSlow(1,1,-1)==.24,"blizzard speed/direction");
        check(FogProfile.end(0)==9f&&FogProfile.end(1)==33f,"eternal fog bounds");
        check(FogProfile.end(14/15f)<31&&FogProfile.end(8/15f)<19,"torch relief is limited");
        for(int i=0;i<100;i++){
            float l=i/100f;
            check(FogProfile.start(l)<FogProfile.end(l),"fog corridor");
            check(FogProfile.end(l)<=FogProfile.end(l+.01f),"monotonic light response");
        }
        check(FogProfile.end(-1)==9&&FogProfile.end(2)==33,"clamp light");
        for(int i=0;i<=15;i+=3)System.out.printf("Fog block light %d: start %.2f, end %.2f%n",i,FogProfile.start(i/15f),FogProfile.end(i/15f));
        int auroras=0,quiet=0,shimmer=0;
        for(int d=0;d<10000;d++){
            long time=24000L*d+16500;
            float a=AmbientProfile.aurora(time,1,0,0),n=AmbientProfile.anomaly(time,0,0);
            if(a>0)auroras++;
            if(AmbientProfile.anomalyType(d)==1)quiet++;
            if(AmbientProfile.anomalyType(d)==2)shimmer++;
            check((n>0)==AmbientProfile.anomalyNight(d),"anomaly calendar");
            check(AmbientProfile.aurora(time,0,0,0)==0&&AmbientProfile.aurora(time,1,1,0)==0&&AmbientProfile.aurora(time,1,0,1)==0,"aurora climate exclusions");
            check(AmbientProfile.anomaly(time,1,0)==0&&AmbientProfile.anomaly(time,0,1)==0,"anomaly weather exclusions");
            check(AmbientProfile.aurora(24000L*d+6000,1,0,0)==0&&AmbientProfile.anomaly(24000L*d+6000,0,0)==0,"daytime exclusions");
        }
        check(auroras>1800&&auroras<2200&&quiet>650&&quiet<900&&shimmer>380&&shimmer<610,"rare deterministic phenomena");
        check(AmbientProfile.room(1,1,0,1)==1&&AmbientProfile.room(1,1,1,1)==0&&AmbientProfile.room(1,0,0,1)==0,"cave enclosure");
        check(AmbientProfile.dungeon(1,0,0,1,false)==0,"leaf roof is not dungeon");
        check(AmbientProfile.dungeon(1,1,0,1,true)>.99f,"real underground room");
        check(AmbientProfile.dungeon(0,0,0,1,true)>.20f,"large underground cave");
        check(AmbientProfile.dungeon(1,1,1,1,true)==0,"bright outside air no dust");
        check(AmbientProfile.occlusion(12,1)>=.65f&&AmbientProfile.occlusion(12,0)==1&&AmbientProfile.occlusion(1,1)==1,"occlusion limits");
        System.out.printf("Ambient schedule: %d aurora, %d quiet, %d shimmer nights / 10000%n",auroras,quiet,shimmer);
        var noon=SkyPalette.sample(0,0,0);
        var dusk=SkyPalette.sample(.25,0,0);
        var night=SkyPalette.sample(.5,0,0);
        var dawn=SkyPalette.sample(.75,0,0);
        check(noon.day()==1&&night.day()==0,"day/night");
        check(dusk.twilight()>.8&&dawn.twilight()>.8&&dusk.dawn()<.01&&dawn.dawn()>.99,"distinct twilight palette");
        check(SkyPalette.sample(0,0,500).violet()==0&&SkyPalette.sample(0,.7f,500).violet()==0,"purple only strong storm");
        float lo=1,hi=0;
        for(int tick=0;tick<20000;tick++) {
            var sample=SkyPalette.sample(tick/20000.0,1,tick);
            lo=Math.min(lo,sample.violet()); hi=Math.max(hi,sample.violet());
            check(sample.violet()>=0&&sample.violet()<=1,"violet bound");
            check(Math.abs(sample.violet()-SkyPalette.sample((tick+1)/20000.0,1,tick+1).violet())<.002,"continuous violet");
        }
        check(hi-lo>.35,"violet varies gradually");
        float r=0,w=0;
        for(int i=0;i<400;i++)r=WeatherModel.approach(r,1,.0025f);
        check(r>.999f&&r<=1,"ramp");
        for(int i=0;i<1800;i++)w=WeatherModel.wetness(w,1);
        check(w>.99f&&w<=1,"wet");
        for(int i=0;i<6251;i++)w=WeatherModel.wetness(w,0);
        check(w<.001,"dry");
        check(WeatherModel.slow(.58f,1,1)==0,"regular rain speed");
        check(Math.abs(WeatherModel.slow(.87f,.5f,-1)-.20)<.0001,"downpour speed");
        check(WeatherModel.slow(1,1,1)==.30,"storm wind cap");
        float min=1,max=0;
        for(int i=0;i<120000;i+=13) {
            float dry=WeatherModel.strength(0,i,78712);
            float drizzle=WeatherModel.strength(.13f,i,78712);
            float rain=WeatherModel.strength(.58f,i,78712);
            float storm=WeatherModel.strength(1,i,78712);
            check(dry==0&&drizzle<.01f&&rain>=drizzle&&storm>=rain&&storm<=1,"stage wind");
            min=Math.min(min,storm);max=Math.max(max,storm);
            check(Math.abs(WeatherModel.direction(i+1,78712)-WeatherModel.direction(i,78712))<.003,"wind direction continuity");
        }
        check(max-min>.25,"storm variation");
        int count=0,isolated=0;
        for(int x=-180;x<180;x++)for(int z=-180;z<180;z++) {
            check(!covered(x,z,0),"dry field");
            if(covered(x,z,1)) {
                check(PuddleField.at(x,z).mayTouch(x,z),"conservative puddle bound");
                count++;
                if(!covered(x-1,z,1)&&!covered(x+1,z,1)&&!covered(x,z-1,1)&&!covered(x,z+1,1)) isolated++;
            }
        }
        float ratio=count/(360f*360);
        check(ratio>.015&&ratio<.09,"sparse coverage "+ratio);
        check(isolated<count*.025,"connected basins");
        // Count the exact circular scan geometry: refresh stripes partition the old full scan,
        // and moving 4 blocks only creates a new border (on fully loaded rainy terrain).
        for(int radius:new int[]{10,15,20}){
            int total=0,newBorder=0; int[] stripe=new int[5];
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)if(x*x+z*z<=radius*radius){
                total++;stripe[(x+radius)%5]++;
                if((x+4)*(x+4)+z*z>radius*radius)newBorder++;
            }
            int peak=java.util.Arrays.stream(stripe).max().orElseThrow();
            check(peak<total*.25,"staggered peak");
            check(newBorder<total*.26,"border reuse");
            System.out.printf("Radius %d: full %d, peak stripe %d, 4-block move %d%n",radius,total,peak,newBorder);
        }
        System.out.printf("Weather checks passed; storm wind %.2f–%.2f; puddles %.2f%% on flat, saturated ground (%d isolated centers)%n",min,max,ratio*100,isolated);
    }
}
