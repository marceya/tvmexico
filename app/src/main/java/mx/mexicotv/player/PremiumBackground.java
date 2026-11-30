package mx.mexicotv.player;
import android.graphics.*;
import android.graphics.drawable.Drawable;

// A lightweight, resolution-independent background; no bitmap, blur or animation.
final class PremiumBackground extends Drawable {
 final int base,accent,warm;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Path path=new Path();
 PremiumBackground(int b,int a,int w){base=b;accent=a;warm=w;}
 @Override public void draw(Canvas canvas){Rect b=getBounds();float w=b.width(),h=b.height();if(w<=0||h<=0)return;int save=canvas.save();canvas.translate(b.left,b.top);
  paint.setShader(new LinearGradient(0,0,w,h,new int[]{base,0xff080811,base},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);
  paint.setShader(new RadialGradient(w*.1f,h*.13f,Math.max(w,h)*.75f,new int[]{(accent&0xffffff)|0x65000000,(accent&0xffffff)|0x00000000},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);
  paint.setShader(new RadialGradient(w*.94f,h*.92f,Math.max(w,h)*.6f,new int[]{(warm&0xffffff)|0x43000000,(warm&0xffffff)},null,Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
  for(int i=0;i<3;i++){path.reset();path.moveTo(-w*.08f,h*(.62f+i*.045f));path.cubicTo(w*.22f,h*.12f,w*.55f,h*.08f,w*1.1f,-h*.13f);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,h*(.002f+i*.005f)));paint.setColor((accent&0xffffff)|(i==0?0x66000000:0x16000000));canvas.drawPath(path,paint);}
  path.reset();path.moveTo(-w*.1f,h*1.12f);path.cubicTo(w*.45f,h*.65f,w*.72f,h*1.02f,w*1.1f,h*.36f);paint.setStrokeWidth(Math.max(1,h*.003f));paint.setColor((warm&0xffffff)|0x72000000);canvas.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);canvas.restoreToCount(save);
 }
 @Override public void setAlpha(int a){} @Override public void setColorFilter(ColorFilter f){} @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
