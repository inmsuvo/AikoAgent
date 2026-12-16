package com.suvo.aiko.core;

import android.content.Context;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class AikoMiniAppsEngine {
    public static final class MiniApp {
        public final String id;
        public final String name;
        public final String description;
        public final String version;
        public final String accentHex;
        public final File indexFile;

        public MiniApp(String id, String name, String description, String version, String accentHex, File indexFile) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.version = version;
            this.accentHex = accentHex;
            this.indexFile = indexFile;
        }
    }

    private static volatile AikoMiniAppsEngine instance;

    public static synchronized AikoMiniAppsEngine get() {
        if (instance == null) instance = new AikoMiniAppsEngine();
        return instance;
    }

    private AikoMiniAppsEngine() {}

    public File getRootDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "aiko_mini_apps");
        if (!dir.exists()) dir.mkdirs();
        seedDefaultsIfNeeded(dir);
        return dir;
    }

    public List<MiniApp> listApps(Context ctx) {
        File root = getRootDir(ctx);
        File[] folders = root.listFiles();
        List<MiniApp> out = new ArrayList<>();
        if (folders == null) return out;
        Arrays.sort(folders, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : folders) {
            if (!f.isDirectory()) continue;
            File idx = new File(f, "index.html");
            if (!idx.exists()) continue;
            String id = f.getName();
            String name = id;
            String desc = "Aiko Mini App";
            String ver = "1.0.0";
            String accent = "#2563EB";
            File manifest = new File(f, "manifest.json");
            if (manifest.exists()) {
                try {
                    JSONObject o = new JSONObject(readStr(manifest));
                    name = o.optString("name", name);
                    desc = o.optString("description", desc);
                    ver = o.optString("version", ver);
                    accent = o.optString("theme_color", accent);
                } catch (Throwable ignored) {}
            }
            out.add(new MiniApp(id, name, desc, ver, accent, idx));
        }
        return out;
    }

    public String createOrUpdateApp(Context ctx, String rawId, String name, String description, String htmlContent) {
        String id = (rawId == null ? "custom_app" : rawId.toLowerCase().replaceAll("[^a-z0-9_-]", "_"));
        if (id.isEmpty()) id = "custom_app";
        File dir = new File(getRootDir(ctx), id);
        if (!dir.exists()) dir.mkdirs();
        try {
            JSONObject manifest = new JSONObject();
            manifest.put("id", id);
            manifest.put("name", (name == null || name.trim().isEmpty()) ? id : name.trim());
            manifest.put("description", (description == null || description.trim().isEmpty()) ? "Built with Aiko" : description.trim());
            manifest.put("version", "1.0.0");
            manifest.put("theme_color", "#2563EB");
            writeStr(new File(dir, "manifest.json"), manifest.toString(2));
            writeStr(new File(dir, "index.html"), htmlContent == null ? "<h1>Empty App</h1>" : htmlContent);
            return "Mini App '" + manifest.optString("name") + "' saved (" + id + "). Open Mini Apps to run it.";
        } catch (Throwable t) {
            return "Failed to save Mini App: " + t.getMessage();
        }
    }

    public boolean deleteApp(Context ctx, String id) {
        File dir = new File(getRootDir(ctx), id);
        if (!dir.exists()) return false;
        File[] c = dir.listFiles();
        if (c != null) for (File f : c) f.delete();
        return dir.delete();
    }

    public String readAppHtml(MiniApp app) {
        return readStr(app.indexFile);
    }

    private void seedDefaultsIfNeeded(File root) {
        if (!new File(root, "focus_timer/index.html").exists()) {
            writeStarter(root, "focus_timer", "Focus Timer", "Pomodoro 25/5 deep work timer with session counter", "#2563EB",
                "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>"
                + "body{margin:0;font-family:system-ui;background:#0b1020;color:#f8fafc;display:flex;flex-direction:column;align-items:center;justify-content:center;min-height:100vh;padding:20px;box-sizing:border-box}"
                + ".card{background:#151d33;border:1px solid #263354;border-radius:24px;padding:28px;width:100%;max-width:340px;text-align:center}"
                + ".time{font-size:64px;font-weight:700;letter-spacing:2px;margin:16px 0;font-variant-numeric:tabular-nums}"
                + ".row{display:flex;gap:10px;justify-content:center;margin-top:14px}"
                + "button{border:none;border-radius:999px;padding:12px 22px;font-size:15px;font-weight:600;cursor:pointer;background:#3b82f6;color:#fff}"
                + "button.sec{background:#1e293b;color:#cbd5e1}"
                + "</style></head><body><div class='card'><div id='mode' style='color:#60a5fa;font-weight:600'>FOCUS · 25 MIN</div>"
                + "<div class='time' id='t'>25:00</div><div id='cnt' style='color:#94a3b8;font-size:13px'>Sessions completed: 0</div>"
                + "<div class='row'><button id='go' onclick='toggle()'>Start</button><button class='sec' onclick='reset()'>Reset</button></div>"
                + "<div class='row'><button class='sec' onclick='setM(25,\"FOCUS · 25 MIN\")'>25m</button><button class='sec' onclick='setM(5,\"BREAK · 5 MIN\")'>5m</button><button class='sec' onclick='setM(50,\"DEEP · 50 MIN\")'>50m</button></div>"
                + "</div><script>let sec=1500,run=false,iv=null,done=parseInt((window.Aiko&&Aiko.storageGet('sessions'))||'0')||0;"
                + "const upd=()=>{const m=String(Math.floor(sec/60)).padStart(2,'0'),s=String(sec%60).padStart(2,'0');t.textContent=m+':'+s;cnt.textContent='Sessions completed: '+done;};"
                + "function setM(m,lbl){run=false;clearInterval(iv);go.textContent='Start';sec=m*60;mode.textContent=lbl;upd();}"
                + "function toggle(){if(run){run=false;clearInterval(iv);go.textContent='Start';}else{run=true;go.textContent='Pause';iv=setInterval(()=>{if(sec>0){sec--;upd();}else{clearInterval(iv);run=false;done++;if(window.Aiko){Aiko.storageSet('sessions',String(done));Aiko.toast('Focus session complete!');}go.textContent='Start';upd();}},1000);}}"
                + "function reset(){setM(25,'FOCUS · 25 MIN');}upd();</script></body></html>");
        }
        if (!new File(root, "habit_tracker/index.html").exists()) {
            writeStarter(root, "habit_tracker", "Habit Tracker", "Daily habits with streaks saved locally", "#16A34A",
                "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>"
                + "body{margin:0;font-family:system-ui;background:#091118;color:#f1f5f9;padding:18px}"
                + ".row{display:flex;gap:8px;margin-bottom:14px}input{flex:1;background:#13202d;border:1px solid #24384d;border-radius:14px;padding:11px 14px;color:#fff;font-size:15px}"
                + "button{border:none;border-radius:14px;padding:11px 16px;background:#22c55e;color:#052e16;font-weight:700}"
                + ".item{display:flex;align-items:center;justify-content:space-between;background:#111c27;border:1px solid #1f3245;border-radius:16px;padding:14px;margin-bottom:10px}"
                + ".done{opacity:.65;text-decoration:line-through}</style></head><body>"
                + "<h2 style='margin:0 0 12px'>Daily Habits</h2><div class='row'><input id='inp' placeholder='Add a habit…'><button onclick='add()'>Add</button></div><div id='list'></div>"
                + "<script>let items=JSON.parse((window.Aiko&&Aiko.storageGet('habits'))||'[]');if(!items.length)items=[{t:'Code 1 hour',d:false,s:3},{t:'Read 20 pages',d:false,s:1}];"
                + "const save=()=>{if(window.Aiko)Aiko.storageSet('habits',JSON.stringify(items));render();};"
                + "function add(){if(!inp.value.trim())return;items.unshift({t:inp.value.trim(),d:false,s:0});inp.value='';save();}"
                + "function tog(i){items[i].d=!items[i].d;items[i].s+=items[i].d?1:-1;if(items[i].s<0)items[i].s=0;save();}"
                + "function del(i){items.splice(i,1);save();}"
                + "function render(){list.innerHTML=items.map((x,i)=>`<div class='item'><div onclick='tog(${i})' style='flex:1'><div class='${x.d?'done':''}' style='font-weight:600'>${x.d?'✓ ':'○ '}${x.t}</div><div style='font-size:12px;color:#4ade80'>Streak: ${x.s}d</div></div><button style='background:#334155;color:#cbd5e1;padding:6px 10px' onclick='del(${i})'>✕</button></div>`).join('');}render();</script></body></html>");
        }
        if (!new File(root, "dev_toolbox/index.html").exists()) {
            writeStarter(root, "dev_toolbox", "Dev Toolbox", "JSON formatter, Base64, URL & Regex tester", "#7C3AED",
                "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>"
                + "body{margin:0;font-family:system-ui;background:#0d0b18;color:#f8fafc;padding:16px}"
                + "textarea{width:100%;height:130px;background:#17132b;border:1px solid #2f2654;border-radius:14px;color:#e2e8f0;padding:12px;box-sizing:border-box;font-family:monospace;font-size:13px}"
                + ".btns{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}button{border:none;border-radius:999px;padding:9px 14px;background:#7c3aed;color:#fff;font-weight:600;font-size:13px}"
                + "pre{background:#121024;border-radius:14px;padding:12px;overflow:auto;font-size:12px;color:#a7f3d0;white-space:pre-wrap}</style></head><body>"
                + "<h2 style='margin:0 0 10px'>Aiko Dev Toolbox</h2><textarea id='src' placeholder='Paste JSON, text, Base64, or URL…'></textarea>"
                + "<div class='btns'><button onclick='fmtJson()'>Format JSON</button><button onclick='b64e()'>Base64 Enc</button><button onclick='b64d()'>Base64 Dec</button><button onclick='urle()'>URL Enc</button><button onclick='urld()'>URL Dec</button></div>"
                + "<pre id='out'>Output appears here…</pre><script>"
                + "const setO=v=>out.textContent=v;"
                + "function fmtJson(){try{setO(JSON.stringify(JSON.parse(src.value),null,2));}catch(e){setO('JSON Error: '+e.message);}}"
                + "function b64e(){try{setO(btoa(unescape(encodeURIComponent(src.value))));}catch(e){setO(e.message);}}"
                + "function b64d(){try{setO(decodeURIComponent(escape(atob(src.value.trim()))));}catch(e){setO(e.message);}}"
                + "function urle(){setO(encodeURIComponent(src.value));}function urld(){try{setO(decodeURIComponent(src.value));}catch(e){setO(e.message);}}</script></body></html>");
        }
        if (!new File(root, "quick_calc/index.html").exists()) {
            writeStarter(root, "quick_calc", "Quick Calc", "Fast scientific expression calculator", "#EA580C",
                "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>"
                + "body{margin:0;font-family:system-ui;background:#120e0b;color:#fff;padding:18px}"
                + "input{width:100%;background:#1f1812;border:1px solid #3d2d20;border-radius:16px;padding:16px;color:#fff;font-size:22px;box-sizing:border-box}"
                + ".res{font-size:38px;font-weight:700;color:#fb923c;margin:16px 0;word-break:break-all}"
                + ".grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}button{border:none;border-radius:14px;padding:16px;font-size:18px;font-weight:600;background:#261d16;color:#fff}"
                + "button.op{background:#ea580c}</style></head><body>"
                + "<input id='expr' placeholder='(125 * 4) + 32' oninput='calc()'><div class='res' id='res'>0</div>"
                + "<div class='grid'>"+buildButtons()+"</div><script>"
                + "function p(v){if(v==='C')expr.value='';else if(v==='⌫')expr.value=expr.value.slice(0,-1);else expr.value+=v;calc();}"
                + "function calc(){try{const c=expr.value.replace(/[^0-9+\\-*/().% ]/g,'');res.textContent=c?String(Function('return ('+c+')')()):'0';}catch(e){res.textContent='…';}}</script></body></html>");
        }
    }

    private static String buildButtons() {
        String[] keys = {"C","(",")","/","7","8","9","*","4","5","6","-","1","2","3","+","0",".","⌫","%"};
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            boolean op = "/".equals(k) || "*".equals(k) || "-".equals(k) || "+".equals(k);
            sb.append("<button").append(op ? " class='op'" : "").append(" onclick=\"p('").append(k).append("')\">").append(k).append("</button>");
        }
        return sb.toString();
    }

    private void writeStarter(File root, String id, String name, String desc, String color, String html) {
        try {
            File dir = new File(root, id);
            if (!dir.exists()) dir.mkdirs();
            JSONObject m = new JSONObject();
            m.put("id", id);
            m.put("name", name);
            m.put("description", desc);
            m.put("version", "1.0.0");
            m.put("theme_color", color);
            writeStr(new File(dir, "manifest.json"), m.toString(2));
            writeStr(new File(dir, "index.html"), html);
        } catch (Throwable ignored) {}
    }

    private static String readStr(File f) {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] b = new byte[(int) Math.min(f.length(), 1024 * 1024)];
            int n = fis.read(b);
            return n > 0 ? new String(b, 0, n, StandardCharsets.UTF_8) : "";
        } catch (Throwable t) {
            return "";
        }
    }

    private static void writeStr(File f, String s) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(s.getBytes(StandardCharsets.UTF_8));
        }
    }
}
