package com.kp.artstudio;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.util.ArrayDeque;

public class MainActivity extends Activity {
    private static final int PICK=10, SAVE=11, BG=0xff12131b, PANEL=0xff202230, ACCENT=0xffb39aff, MUTED=0xffa9aabb;
    private Bitmap current;
    private final ArrayDeque<Bitmap> undo=new ArrayDeque<>(), redo=new ArrayDeque<>();
    private ImageView canvas; private TextView info; private LinearLayout controls; private Button undoButton,redoButton;
    private boolean busy=false; private String exportType="image/png";
    private int d(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int c,int radius){GradientDrawable s=new GradientDrawable();s.setColor(c);s.setCornerRadius(d(radius));return s;}
    private TextView label(String t,int size,int c){TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(c);return v;}
    private Button button(String t,Runnable r){Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setTextColor(0xfff7f5ff);b.setTextSize(13);b.setBackground(shape(PANEL,12));b.setPadding(d(12),0,d(12),0);b.setOnClickListener(v->r.run());return b;}
    private void addButton(LinearLayout row,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,d(48));p.setMargins(d(3),d(4),d(3),d(4));row.addView(b,p);}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void scrollRow(LinearLayout parent,LinearLayout row){HorizontalScrollView s=new HorizontalScrollView(this);s.setHorizontalScrollBarEnabled(false);s.addView(row);parent.addView(s,new LinearLayout.LayoutParams(-1,-2));}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);root.setPadding(d(12),d(8),d(12),d(8));setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((view,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());view.setPadding(d(12)+bars.left,d(8)+bars.top,d(12)+bars.right,d(8)+bars.bottom);return insets;});root.requestApplyInsets();}
        TextView name=label("KP  /  ART STUDIO",21,0xfff7f5ff);name.setTypeface(null,Typeface.BOLD);root.addView(name);
        info=label("OFFLINE EDITOR  ·  ALPHA 01",11,MUTED);root.addView(info);
        LinearLayout top=row();addButton(top,button("Open photo",this::pick));undoButton=button("Undo",this::undo);redoButton=button("Redo",this::redo);addButton(top,undoButton);addButton(top,redoButton);Button save=button("Export",this::exportMenu);save.setBackground(shape(0xff6347b0,12));addButton(top,save);scrollRow(root,top);
        FrameLayout frame=new FrameLayout(this);frame.setBackground(shape(0xff0b0c12,16));LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,0,1);fp.setMargins(0,d(10),0,d(10));root.addView(frame,fp);
        canvas=new ImageView(this);canvas.setScaleType(ImageView.ScaleType.FIT_CENTER);canvas.setContentDescription("Photo editing preview");frame.addView(canvas,new FrameLayout.LayoutParams(-1,-1));
        TextView empty=label("+\nOpen a photo to create",22,MUTED);empty.setGravity(Gravity.CENTER);frame.addView(empty,new FrameLayout.LayoutParams(-1,-1));empty.setOnClickListener(v->pick());canvas.setTag(empty);
        controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);root.addView(controls);
        LinearLayout tools=row();addButton(tools,button("Adjust",this::adjust));addButton(tools,button("Filters",this::filters));addButton(tools,button("Crop",this::cropMenu));addButton(tools,button("Rotate",()->transform(false)));addButton(tools,button("Flip",()->transform(true)));addButton(tools,button("Text",this::textMenu));scrollRow(root,tools);
        root.addView(label("LOCAL PROCESSING  •  NO ACCOUNT REQUIRED",10,MUTED));refresh();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private boolean ready(){if(busy){toast("Processing photo");return false;}if(current==null){toast("Open a photo first");return false;}return true;}
    private void pick(){if(busy)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(req==PICK){load(uri);}else if(req==SAVE&&current!=null){save(uri);}}
    private void load(Uri uri){busy=true;new Thread(()->{try{Bitmap decoded;if(android.os.Build.VERSION.SDK_INT>=28){decoded=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,header,src)->{int w=header.getSize().getWidth(),h=header.getSize().getHeight();float f=Math.min(1f,2048f/Math.max(w,h));decoder.setTargetSize(Math.max(1,Math.round(w*f)),Math.max(1,Math.round(h*f)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});}else{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>2048)o.inSampleSize*=2;o.inJustDecodeBounds=false;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){decoded=BitmapFactory.decodeStream(in,null,o);}}if(decoded==null)throw new Exception("Decode failed");final Bitmap next=decoded;runOnUiThread(()->{busy=false;current=next;undo.clear();redo.clear();controls.removeAllViews();refresh();});}catch(Exception|OutOfMemoryError ex){runOnUiThread(()->{busy=false;toast("Unable to open image");});}}).start();}
    private void refresh(){canvas.clearColorFilter();canvas.setImageBitmap(current);((View)canvas.getTag()).setVisibility(current==null?View.VISIBLE:View.GONE);info.setText(current==null?"OFFLINE EDITOR  ·  ALPHA 01":current.getWidth()+" × "+current.getHeight()+"  ·  OFFLINE EDITOR");undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());undoButton.setAlpha(undo.isEmpty()?.4f:1f);redoButton.setAlpha(redo.isEmpty()?.4f:1f);}
    private void commit(Bitmap next){if(next==null||next==current)return;undo.push(current);while(undo.size()>3)undo.removeLast();redo.clear();current=next;controls.removeAllViews();refresh();}
    private void undo(){if(!ready()||undo.isEmpty())return;redo.push(current);current=undo.pop();controls.removeAllViews();refresh();}
    private void redo(){if(!ready()||redo.isEmpty())return;undo.push(current);current=redo.pop();controls.removeAllViews();refresh();}
    private Bitmap colored(ColorMatrix m){Bitmap b=Bitmap.createBitmap(current.getWidth(),current.getHeight(),Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColorFilter(new ColorMatrixColorFilter(m));new Canvas(b).drawBitmap(current,0,0,p);return b;}
    private void adjust(){if(!ready())return;canvas.clearColorFilter();controls.removeAllViews();TextView value=label("Brightness  0",14,ACCENT);controls.addView(value);SeekBar s=new SeekBar(this);s.setMax(200);s.setProgress(100);controls.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean fromUser){value.setText("Brightness  "+(n-100));canvas.setColorFilter(new ColorMatrixColorFilter(bright(n-100)));}});LinearLayout r=row();addButton(r,button("Cancel",()->{canvas.clearColorFilter();controls.removeAllViews();}));addButton(r,button("Apply",()->{canvas.clearColorFilter();commit(colored(bright(s.getProgress()-100)));}));controls.addView(r);}
    private ColorMatrix bright(int n){return new ColorMatrix(new float[]{1,0,0,0,n,0,1,0,0,n,0,0,1,0,n,0,0,0,1,0});}
    private void filters(){if(!ready())return;canvas.clearColorFilter();controls.removeAllViews();LinearLayout r=row();addButton(r,button("Mono",()->{ColorMatrix m=new ColorMatrix();m.setSaturation(0);commit(colored(m));}));addButton(r,button("Vivid",()->{ColorMatrix m=new ColorMatrix();m.setSaturation(1.6f);commit(colored(m));}));addButton(r,button("Warm",()->commit(colored(new ColorMatrix(new float[]{1.1f,0,0,0,8,0,1,0,0,0,0,0,.88f,0,0,0,0,0,1,0})))));addButton(r,button("Invert",()->commit(colored(new ColorMatrix(new float[]{-1,0,0,0,255,0,-1,0,0,255,0,0,-1,0,255,0,0,0,1,0})))));scrollRow(controls,r);}
    private void cropMenu(){if(!ready())return;canvas.clearColorFilter();controls.removeAllViews();LinearLayout r=row();addButton(r,button("1:1",()->crop(1)));addButton(r,button("4:5",()->crop(.8f)));addButton(r,button("16:9",()->crop(16f/9)));addButton(r,button("9:16",()->crop(9f/16)));scrollRow(controls,r);}
    private void crop(float ratio){if(!ready())return;int w=current.getWidth(),h=current.getHeight();int nw=w,nh=h;if(w/(float)h>ratio)nw=Math.max(1,Math.round(h*ratio));else nh=Math.max(1,Math.round(w/ratio));commit(Bitmap.createBitmap(current,(w-nw)/2,(h-nh)/2,nw,nh));}
    private void transform(boolean flip){if(!ready())return;Matrix m=new Matrix();if(flip)m.setScale(-1,1);else m.setRotate(90);commit(Bitmap.createBitmap(current,0,0,current.getWidth(),current.getHeight(),m,true));}
    private void textMenu(){if(!ready())return;EditText text=new EditText(this);text.setHint("Myanmar / ไทย / English");new AlertDialog.Builder(this).setTitle("Add text · bottom center").setView(text).setNegativeButton("Cancel",null).setPositiveButton("Add",(a,b)->{String s=text.getText().toString().trim();if(s.isEmpty())return;Bitmap next=current.copy(Bitmap.Config.ARGB_8888,true);Canvas c=new Canvas(next);android.text.TextPaint p=new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);p.setTextSize(Math.max(10,next.getWidth()*.065f));p.setShadowLayer(3,1,2,Color.BLACK);int width=Math.max(1,(int)(next.getWidth()*.86));android.text.StaticLayout layout=android.text.StaticLayout.Builder.obtain(s,0,s.length(),p,width).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(5).setEllipsize(android.text.TextUtils.TruncateAt.END).build();c.translate((next.getWidth()-width)/2f,Math.max(0,next.getHeight()-layout.getHeight()-next.getHeight()*.07f));layout.draw(c);commit(next);}).show();}
    private void exportMenu(){if(!ready())return;canvas.clearColorFilter();controls.removeAllViews();new AlertDialog.Builder(this).setTitle("Export image").setItems(new String[]{"PNG · lossless","JPG · 95% quality"},(dlg,n)->{exportType=n==0?"image/png":"image/jpeg";Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(exportType);i.putExtra(Intent.EXTRA_TITLE,"KP-Art-"+System.currentTimeMillis()+(n==0?".png":".jpg"));startActivityForResult(i,SAVE);}).show();}
    private void save(Uri uri){Bitmap image=current;String mime=exportType;busy=true;new Thread(()->{boolean ok=false;try(OutputStream out=getContentResolver().openOutputStream(uri)){ok=out!=null&&image.compress(mime.equals("image/png")?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,95,out);}catch(Exception e){}final boolean success=ok;runOnUiThread(()->{busy=false;toast(success?"Image exported":"Export failed");});}).start();}
}
