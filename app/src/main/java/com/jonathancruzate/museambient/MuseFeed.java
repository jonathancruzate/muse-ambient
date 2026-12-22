package com.jonathancruzate.museambient;
import org.json.*; import java.util.*;
/** Model for the Muse integration feed. See MUSE-FEED.md. All fields optional. */
public class MuseFeed {
    public String houseMode, daisyStatus, daisyNote, nextEventTitle, nextEventTime, nowPlaying, messageText, messageExpiresAt, briefTitle, updatedAt;
    public List<String> whoHome=new ArrayList<>(), alerts=new ArrayList<>(), briefLines=new ArrayList<>();
    /** Wall calendar (v0.4.0): sourced from the Muse Dash compilation via
     *  the producer. calendarMonth is "YYYY-MM"; calendarDays maps a
     *  day-of-month to that day's events (max 4 carried, total may be
     *  higher). Empty when the feed carries no calendar field. */
    public String calendarMonth, calendarCompiledAt;
    public static class CalEvent { public String title, time; public boolean allDay; }
    public HashMap<Integer,List<CalEvent>> calendarEvents=new HashMap<>();
    public HashMap<Integer,Integer> calendarTotals=new HashMap<>();
    public boolean hasCalendar(){ return calendarMonth!=null && !calendarMonth.isEmpty(); }
    /** Muse Dash items (v0.4.2): readable text lines compiled by the
     *  Muse Dash refresh (today's events, then the Dash's top open
     *  items), preformatted for the dashboard footer register. Event
     *  lines arrive as {time, title} and are flattened to
     *  "time   title" (title alone when all-day); item lines arrive as
     *  {text}. Empty when the feed carries no dash field. */
    public String dashCompiledAt, dashDate;
    public List<String> dashLines=new ArrayList<>();
    public boolean hasDash(){ return !dashLines.isEmpty(); }
    public boolean hasBrief(){return briefTitle!=null||!briefLines.isEmpty();}
    public boolean messageActive(){
        if(messageText==null||messageText.trim().isEmpty())return false;
        if(messageExpiresAt==null)return true;
        long exp=parseIso(messageExpiresAt); return exp==0||System.currentTimeMillis()<exp;
    }
    static long parseIso(String s){
        try{ java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX",Locale.US); return f.parse(s).getTime(); }catch(Exception e){
        try{ java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US); f.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return f.parse(s).getTime(); }catch(Exception e2){return 0;}}
    }
    public static MuseFeed parse(String json) throws Exception {
        MuseFeed m=new MuseFeed(); JSONObject j=new JSONObject(json);
        m.houseMode=j.optString("houseMode",null); m.nowPlaying=j.optString("nowPlaying",null); m.updatedAt=j.optString("updatedAt",null);
        JSONArray w=j.optJSONArray("whoHome"); if(w!=null)for(int i=0;i<w.length();i++)m.whoHome.add(w.optString(i));
        JSONObject d=j.optJSONObject("daisy"); if(d!=null){m.daisyStatus=d.optString("status",null); m.daisyNote=d.optString("note",null);}
        JSONObject e=j.optJSONObject("nextEvent"); if(e!=null){m.nextEventTitle=e.optString("title",null); m.nextEventTime=e.optString("time",null);}
        JSONArray a=j.optJSONArray("alerts"); if(a!=null)for(int i=0;i<a.length();i++)m.alerts.add(a.optString(i));
        JSONObject msg=j.optJSONObject("message"); if(msg!=null){m.messageText=msg.optString("text",null); m.messageExpiresAt=msg.optString("expiresAt",null);}
        JSONObject b=j.optJSONObject("brief"); if(b!=null){m.briefTitle=b.optString("title",null); JSONArray l=b.optJSONArray("lines"); if(l!=null)for(int i=0;i<Math.min(4,l.length());i++)m.briefLines.add(l.optString(i));}
        JSONObject cal=j.optJSONObject("calendar"); if(cal!=null){m.calendarMonth=cal.optString("month",null); m.calendarCompiledAt=cal.optString("compiledAt",null); JSONObject days=cal.optJSONObject("days"); if(days!=null&&m.calendarMonth!=null){ java.util.Iterator<String> keys=days.keys(); while(keys.hasNext()){ String key=keys.next(); if(key==null||key.length()!=10||!key.startsWith(m.calendarMonth))continue; int dom; try{dom=Integer.parseInt(key.substring(8));}catch(Exception ex){continue;} JSONObject dayObj=days.optJSONObject(key); if(dayObj==null)continue; m.calendarTotals.put(dom,dayObj.optInt("total",0)); JSONArray evs=dayObj.optJSONArray("events"); List<CalEvent> list=new ArrayList<>(); if(evs!=null)for(int i=0;i<evs.length();i++){ JSONObject eo=evs.optJSONObject(i); if(eo==null)continue; CalEvent ce=new CalEvent(); ce.title=eo.optString("title",null); ce.time=eo.isNull("time")?null:eo.optString("time",null); ce.allDay=eo.optBoolean("allDay",false); list.add(ce);} m.calendarEvents.put(dom,list); } }}
        JSONObject dash=j.optJSONObject("dash"); if(dash!=null){m.dashCompiledAt=dash.optString("compiledAt",null); m.dashDate=dash.optString("date",null); JSONArray dl=dash.optJSONArray("lines"); if(dl!=null)for(int i=0;i<dl.length()&&m.dashLines.size()<6;i++){ JSONObject lo=dl.optJSONObject(i); if(lo==null)continue; String title=lo.optString("title",null); if(title!=null&&!title.trim().isEmpty()){ String time=lo.isNull("time")?null:lo.optString("time",null); m.dashLines.add(time!=null&&!time.trim().isEmpty()? time.trim()+"   "+title.trim() : title.trim()); } else { String text=lo.optString("text",null); if(text!=null&&!text.trim().isEmpty())m.dashLines.add(text.trim()); } }}
        return m;
    }
}
