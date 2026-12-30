import com.lesha_top1972.basedefense.weather.WeatherModel;
import com.lesha_top1972.basedefense.weather.WeatherModel.Mode;
import com.lesha_top1972.basedefense.weather.PuddleField;
public class WeatherCheck {
    private static void check(boolean b,String m) { if(!b) throw new AssertionError(m); }
    private static boolean covered(int x,int z,float wet) {
        var p=PuddleField.at(x,z);
        return p!=null && wet>p.threshold() && PuddleField.Patch.edge(p.u(x+.5,z+.5),p.v(x+.5,z+.5),p.fill(wet))>0;
    }
    public static void main(String[] args) {
        check(WeatherModel.rainTarget(Mode.AUTO,false,false,true,1000)==0,"clear");
        check(WeatherModel.rainTarget(Mode.AUTO,true,true,true,30)<.12,"overcast");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,120)==.13f,"drizzle");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,400)==.58f,"rain");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,true,650)==.87f,"heavy");
        check(WeatherModel.rainTarget(Mode.AUTO,true,false,false,650)==.58f,"ordinary rain");
        check(WeatherModel.rainTarget(Mode.AUTO,true,true,false,650)==1,"storm");
        check(WeatherModel.rainTarget(Mode.STORM,false,false,false,0)==1,"manual");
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
                count++;
                if(!covered(x-1,z,1)&&!covered(x+1,z,1)&&!covered(x,z-1,1)&&!covered(x,z+1,1)) isolated++;
            }
        }
        float ratio=count/(360f*360);
        check(ratio>.015&&ratio<.09,"sparse coverage "+ratio);
        check(isolated<count*.025,"connected basins");
        System.out.printf("Weather checks passed; storm wind %.2f–%.2f; puddles %.2f%% on flat, saturated ground (%d isolated centers)%n",min,max,ratio*100,isolated);
    }
}
