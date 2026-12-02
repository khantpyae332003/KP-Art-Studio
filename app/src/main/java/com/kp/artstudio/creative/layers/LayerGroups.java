package com.kp.artstudio.creative.layers;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.UUID;

/** Flat schema-1 grouping metadata. Grouping never changes stacking order or source assets. */
public final class LayerGroups {
    private LayerGroups() {}
    private static JSONObject copy(JSONObject scene) throws JSONException {
        if(scene==null||scene.optJSONArray("layers")==null)throw new IllegalArgumentException("Invalid scene");
        return new JSONObject(scene.toString());
    }
    /** Group a contiguous, unlocked, currently ungrouped range. Return a new snapshot. */
    public static JSONObject group(JSONObject scene,int first,int last) throws JSONException {
        JSONObject out=copy(scene);JSONArray layers=out.getJSONArray("layers");
        if(first<0||last>=layers.length()||first>=last)throw new IllegalArgumentException("Select two or more contiguous layers");
        for(int i=first;i<=last;i++){JSONObject l=layers.getJSONObject(i);
            if(l.optBoolean("locked")||!l.optString("groupId","").isEmpty())throw new IllegalArgumentException("Layer locked or already grouped");}
        String id=UUID.randomUUID().toString();
        for(int i=first;i<=last;i++)layers.getJSONObject(i).put("groupId",id);
        return out;
    }
    public static JSONObject ungroup(JSONObject scene,int member) throws JSONException {
        JSONObject out=copy(scene);JSONArray layers=out.getJSONArray("layers");
        if(member<0||member>=layers.length())throw new IllegalArgumentException("Invalid index");
        String id=layers.getJSONObject(member).optString("groupId","");
        if(id.isEmpty())return out;
        for(int i=0;i<layers.length();i++){JSONObject l=layers.getJSONObject(i);
            if(id.equals(l.optString("groupId",""))&&l.optBoolean("locked"))throw new IllegalArgumentException("Locked group");}
        for(int i=0;i<layers.length();i++){JSONObject l=layers.getJSONObject(i);
            if(id.equals(l.optString("groupId","")))l.remove("groupId");}
        return out;
    }
    /** Atomic translation of all members. Reject locked members and invalid resulting coordinates. */
    public static JSONObject translate(JSONObject scene,int member,double dx,double dy) throws JSONException {
        JSONObject out=copy(scene);JSONArray layers=out.getJSONArray("layers");
        if(member<0||member>=layers.length()||!Double.isFinite(dx)||!Double.isFinite(dy))
            throw new IllegalArgumentException("Invalid translation");
        String id=layers.getJSONObject(member).optString("groupId","");
        if(id.isEmpty())throw new IllegalArgumentException("Not grouped");
        for(int i=0;i<layers.length();i++){JSONObject l=layers.getJSONObject(i);
            if(!id.equals(l.optString("groupId","")))continue;
            double x=l.optDouble("x",0)+dx,y=l.optDouble("y",0)+dy;
            if(l.optBoolean("locked")||!Double.isFinite(x)||!Double.isFinite(y)||Math.abs(x)>100000||Math.abs(y)>100000)
                throw new IllegalArgumentException("Invalid group member");
            l.put("x",x);l.put("y",y);}
        return out;
    }
}
