package id.scndoc.app;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Floating sheets for tasks and compact cards for decisions. */
final class Panel {
    final MainActivity a;
    final Dialog dialog;
    final LinearLayout body,content,footer;
    final boolean center;
    final int accent;
    static final int RED=0xffbd3342, GREEN=0xff09755c;
    int dp(int n){return a.dp(n);}
    Panel(MainActivity host,String title,int glyph,int color,boolean compact){
        a=host;accent=color;center=compact;
        dialog=new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        body=new LinearLayout(a){
            protected void onMeasure(int w,int h){
                int limit=(int)(a.getWindow().getDecorView().getHeight()*.86);
                if(MeasureSpec.getMode(h)!=MeasureSpec.UNSPECIFIED)limit=Math.min(limit,MeasureSpec.getSize(h));
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST));
            }
        };
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(a.shape(a.surface,28));body.setClipToOutline(true);
        body.setPadding(dp(18),dp(18),dp(18),dp(14));
        LinearLayout header=a.line(body);
        ImageView mark=a.icon(glyph,a.tint(accent));
        mark.setBackground(a.shape((accent&0xffffff)|0x16000000,16));
        header.addView(mark,dp(44),dp(44));
        TextView heading=a.text(title,21,a.ink);
        heading.setTypeface(Typeface.DEFAULT_BOLD);heading.setLetterSpacing(-.03f);
        heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.setPadding(dp(12),0,dp(4),0);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        if(compact&&glyph==R.drawable.ic_delete){
            mark.setVisibility(View.GONE);heading.setGravity(Gravity.CENTER);
            heading.setTextSize(18);heading.setPadding(0,dp(6),0,dp(12));
        }
        if(!compact){
            ImageView close=a.icon(R.drawable.ic_close,a.secondary);
            close.setContentDescription(Lang.text(R.string.ui_close));
            a.clickable(close,dialog::dismiss,Color.TRANSPARENT,24);
            header.addView(close,dp(48),dp(48));
        }
        ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);
        content=a.column();content.setPadding(0,dp(12),0,dp(8));
        content.setFocusableInTouchMode(true);
        scroll.addView(content,-1,-2);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        footer=a.line(body);
    }
    void show(){
        dialog.setContentView(body);
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(center?.35f:.27f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        w.setGravity(center?Gravity.CENTER:Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        WindowManager.LayoutParams params=w.getAttributes();
        params.y=center?0:dp(14);
        params.windowAnimations=0;w.setAttributes(params);
        dialog.show();
        w.setLayout(Math.min(dp(center?370:490),a.getWindow().getDecorView().getWidth()-dp(center?40:24)),-2);
        body.setAlpha(0);body.setTranslationY(dp(center?6:28));
        if(center){body.setScaleX(.96f);body.setScaleY(.96f);}
        body.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setDuration(190)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(2)).start();
    }
    void close(){dialog.dismiss();}
    void note(String s){
        TextView t=a.text(s,14,a.secondary);t.setLineSpacing(dp(3),1);
        t.setPadding(dp(5),dp(4),dp(5),dp(9));content.addView(t,-1,-2);
    }
    void title(String s){
        TextView t=a.text(s,15,a.ink);t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4),dp(10),0,dp(6));content.addView(t,-1,-2);
    }
    void action(String label,boolean primary,Runnable task){
        Button button=a.button(label,primary,task);
        a.clickable(button,task,primary?accent:a.soft,26);
        a.cell(footer,button,50,center&&accent==RED?1f:primary?1.4f:1f);
    }
    void askDelete(Runnable yes){
        action("No",false,this::close);
        action("Yes",true,()->{close();yes.run();});
        show();
    }
    void confirm(String message,String label,Runnable ok){
        note(message);action(Lang.text(R.string.ui_cancel),false,this::close);action(label,true,()->{close();ok.run();});show();
    }
    void row(String label,int icon,int tint,Runnable task){
        LinearLayout item=a.line(content);item.setPadding(dp(5),dp(8),dp(5),dp(8));
        ImageView badge=a.icon(icon,a.tint(tint));
        badge.setBackground(a.shape((tint&0xffffff)|0x14000000,13));item.addView(badge,dp(39),dp(39));
        TextView t=a.text(label,15,tint==RED?a.tint(RED):a.ink);
        t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setPadding(dp(13),0,dp(4),0);
        item.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        item.addView(a.icon(R.drawable.ic_next,0xff99a1af),dp(17),dp(17));
        a.clickable(item,()->{close();task.run();},Color.TRANSPARENT,16);
    }
    EditText input(String hint,boolean multiline){
        EditText field=new EditText(a);field.setHint(hint);field.setSingleLine(!multiline);
        field.setTextColor(a.ink);field.setHintTextColor(a.secondary);field.setTextSize(16);
        field.setPadding(dp(15),dp(14),dp(15),dp(14));field.setBackground(a.shape(a.soft,16));
        if(multiline){field.setGravity(Gravity.TOP);field.setMinLines(4);field.setLineSpacing(dp(3),1);}
        content.addView(field,-1,-2);return field;
    }
    final class Choice {
        final LinearLayout box=a.column();
        final LinearLayout strip=new LinearLayout(a);
        int selected;
        IntConsumer changed=i->{};
        Choice(String caption,String[] labels,int index){
            content.addView(box,-1,-2);
            TextView name=a.text(caption,14,a.ink);name.setTypeface(Typeface.create("sans-serif-medium",0));
            name.setPadding(dp(4),dp(10),0,dp(7));if(!caption.isEmpty())box.addView(name,-1,-2);
            HorizontalScrollView rail=new HorizontalScrollView(a);rail.setHorizontalScrollBarEnabled(false);
            rail.setFillViewport(true);rail.addView(strip,-2,-2);box.addView(rail,-1,-2);
            for(int i=0;i<labels.length;i++){
                int id=i;
                TextView t=a.text(labels[i],14,a.ink);t.setGravity(Gravity.CENTER);t.setSingleLine();
                t.setPadding(dp(13),0,dp(13),0);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(46),1);
                lp.setMargins(dp(2),0,dp(2),dp(5));strip.addView(t,lp);
            }
            select(index);
            rail.post(()->rail.scrollTo(strip.getChildAt(selected).getLeft()-dp(20),0));
        }
        void select(int id){
            selected=id;
            for(int i=0;i<strip.getChildCount();i++){
                final int n=i;
                TextView t=(TextView)strip.getChildAt(i);
                t.setSelected(i==id);t.setTextColor(i==id?Color.WHITE:a.ink);
                a.clickable(t,()->select(n),i==id?accent:a.soft,15);
            }
            changed.accept(id);
        }
    }
    Choice choose(String title,String[] labels,int selected){return new Choice(title,labels,selected);}
}
