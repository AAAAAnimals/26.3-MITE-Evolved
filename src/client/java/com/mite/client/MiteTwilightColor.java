package com.mite.client;

import com.mite.content.MiteWeather;
import com.mite.content.MiteWorldRng;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/** aei.a(float,float):113-183, including forecast dawn, dated sunset and rain alpha. */
public final class MiteTwilightColor {
    private MiteTwilightColor() {}
    private record Forecast(int day,int type) {}
    private static final java.util.Map<ClientLevel,Forecast> FORECASTS=new java.util.WeakHashMap<>();
    public static Vector4f color(ClientLevel level,float angleRadians,float partial) {
        if(level.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return null;
        float cos=Mth.cos(angleRadians);
        if(cos<-.4F || cos>.4F)return null;
        float t=cos/.4F*.5F+.5F;
        float alpha=1-(1-Mth.sin(t*(float)Math.PI))*.99F;alpha*=alpha;
        float r=t*.3F+.7F,g=t*t*.7F+.2F,b=.2F;
        long time=level.getOverworldClockTime();int day=MiteWeather.dayOfWorld(time);
        boolean dawn=(time+6000L)%24000L/1000L<12;
        if(dawn) {
            Forecast cached=FORECASTS.get(level);
            if(cached==null||cached.day()!=day){cached=new Forecast(day,forecast(level,time,day));FORECASTS.put(level,cached);}
            if(cached.type()==0) {
                g*=1.2F;float w=t*t,keep=1-w;
                r=r*keep+(r+1)*.5F*w;g=g*keep+(g+.7F)*.5F*w;b=b*keep+(b+.4F)*.5F*w;
            } else if(cached.type()==2) {
                float keep=1-t;r=r*keep+(r+1)*.5F*t;g=g*keep+g*.5F*t;b=b*keep+b*.5F*t;
            }
        } else {
            int index=(int)(MiteWorldRng.initializedSeed()*15771L+MiteWeather.getClientWorldCreationTime()+day);
            float[] table=MiteWorldRng.requireInitialized().float1MinusFloat1;
            float bf=1+table[++index&32767]*.6F;if(bf<.6F)bf=1+bf-.5F;
            b=Mth.clamp(b*bf,0,1);
            if(bf>.6F&&bf<1.4F){float gf=1+table[++index&32767]*.2F;if(gf>1.1F)gf=1;g=Mth.clamp(g*gf,0,1);}
        }
        return new Vector4f(r,g,b,alpha*(1-level.getRainLevel(partial)));
    }
    private static int forecast(ClientLevel level,long time,int day) {
        long start=(day-1L)*24000L-6000L,end=start+23999;
        boolean rain=false,storm=false;
        for(var e:MiteWeather.weatherEventsForToday(level,time)) {
            storm|=e.hasStorm()&&((e.startOfStorm>=start+4000&&e.startOfStorm<=end)
                    ||e.startOfStorm<=start+6000&&e.endOfStorm>start+6000);
            rain|=e.start>=start+4000&&e.start<=end||e.start<=start+6000&&e.end>start+6000;
        }
        return storm?2:rain?1:0;
    }
}
