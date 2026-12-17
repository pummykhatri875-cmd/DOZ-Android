package in.doz.dtool;
import android.app.*;import android.os.*;import android.content.*;import android.graphics.Color;import android.widget.*;import android.view.*;import org.json.*;
public class MainActivity extends Activity {
 LinearLayout root; android.content.SharedPreferences prefs; String[] modules={"Social Media","SEO & Backlinks","Websites","Google Business Profile","Competitors","Keywords"}; String project="";
 int dp(int x){return (int)(x*getResources().getDisplayMetrics().density);}
 public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("dtool",0);home();}
 void base(String title){ScrollView s=new ScrollView(this);s.setFillViewport(true);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(20),dp(48),dp(20),dp(32));root.setBackgroundColor(Color.rgb(244,246,249));s.addView(root);setContentView(s);TextView t=new TextView(this);t.setText(title);t.setTextSize(28);t.setTextColor(0xff18304a);root.addView(t);}
 void button(String label,Runnable r){Button b=new Button(this);b.setText(label);b.setAllCaps(false);root.addView(b);b.setOnClickListener(v->r.run());}
 void note(String t){TextView v=new TextView(this);v.setText(t);v.setTextSize(16);v.setPadding(0,dp(12),0,dp(12));root.addView(v);}
 JSONArray arr(String k){try{return new JSONArray(prefs.getString(k,"[]"));}catch(Exception e){return new JSONArray();}}
 void save(String k,JSONArray a){prefs.edit().putString(k,a.toString()).apply();}
 void home(){base("D TOOL");note("Digital Orbit Zone • Project workspace");button("+ Add project",()->add("projects","Project name",()->home()));JSONArray a=arr("projects");for(int i=0;i<a.length();i++){String p=a.optString(i);button(p,()->{project=p;dashboard();});}if(a.length()==0)note("Add your first project to get started.");}
 void dashboard(){base(project);button("All projects",()->home());for(String m:modules)button(m,()->module(m));}
 void module(String m){base(m);note(project+" • Local workspace");button("Back to modules",()->dashboard());String k="project:"+project+":"+m;button("+ Add record",()->add(k,"Enter task, URL, keyword or notes",()->module(m)));JSONArray a=arr(k);for(int i=0;i<a.length();i++){final int n=i;String item=a.optString(i);button(item,()->new AlertDialog.Builder(this).setTitle(item).setItems(new String[]{"Edit","Delete"},(d,w)->{if(w==0){EditText e=new EditText(this);e.setText(item);new AlertDialog.Builder(this).setTitle("Edit record").setView(e).setPositiveButton("Save",(dd,ww)->{try{a.put(n,e.getText().toString());save(k,a);module(m);}catch(Exception ex){}}).setNegativeButton("Cancel",null).show();}else{a.remove(n);save(k,a);module(m);}}).show());}note("Records are stored on this device. Live integrations are not enabled.");}
 void add(String k,String hint,Runnable done){EditText e=new EditText(this);e.setHint(hint);new AlertDialog.Builder(this).setTitle("Add").setView(e).setPositiveButton("Save",(d,w)->{String t=e.getText().toString().trim();if(!t.isEmpty()){JSONArray a=arr(k);a.put(t);save(k,a);}done.run();}).setNegativeButton("Cancel",null).show();}
}
