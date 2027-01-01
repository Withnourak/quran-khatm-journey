package com.withnourak.khatm;
import java.util.Arrays;
/** Hears recitation piece by piece. Sound goes in as it comes; out comes, for every 40 ms, how likely each Arabic letter is (one byte each,
    -16 ln p), for the piece being recited so far. A piece ends at a pause, or at a gap between two words when it grows long.
    Knows nothing about Android, so the same code is tested on a computer. */
class Ear {
  /** Log-mel frames in (80 numbers every 10 ms), log-probabilities out (31 letters every 40 ms). */
  interface Net { float[] run(float[] x,int frames) throws Exception; }
  interface Out { void heard(byte[] q,boolean last); }
  static final int RATE=16000, WIN=400, HOP=160, FFT=512, MEL=80, N=31, SEP=30, LONG=24*RATE, CELL=RATE/50, PAUSE=18, EDGE=RATE/10;
  static float RISE=.22f;
  final Net net; final Out out; private float[] buf=new float[RATE*70]; private int len,seen; private final Object lock=new Object();
  private float[] feat=new float[0]; private int from=-1,done; // where the piece in feat starts, and its frames that will not change any more
  // the pause finder: level every 20 ms, against the quietest and the loudest of the last 8 seconds
  private final float[] hist=new float[400]; private int hn,cell,start=-1,quiet;
  Ear(Net n,Out o){ net=n; out=o; }
  /** From the recording thread. */
  void add(short[] s,int n){ synchronized(lock){ if(len+n>buf.length) shift(len+n-buf.length+RATE); for(int i=0;i<n;i++) buf[len++]=s[i]/32768f; } }
  private void shift(int cut){ cut=Math.min(len,(cut+CELL-1)/CELL*CELL); System.arraycopy(buf,cut,buf,0,len-cut); len-=cut; seen=Math.max(0,seen-cut); cell=Math.max(0,cell-cut/CELL); if(start>=0) start=Math.max(0,start-cut); from=-1; }
  int waiting(){ synchronized(lock){ return len-seen; } }
  /** From the working thread: one look at the piece so far. end: the reciter pressed stop. */
  void step(boolean end) throws Exception { float[] x; synchronized(lock){ if(!end&&len-seen<RATE/5) return; x=Arrays.copyOf(buf,len); seen=len; }
    int shut=-1; for(;(cell+1)*CELL<=x.length;cell++){ double p=1e-10; int z=Math.max(0,cell-2)*CELL; for(int i=z;i<(cell+1)*CELL;i++) p+=x[i]*x[i]; float e=(float)(10*Math.log10(p/((cell+1)*CELL-z))); hist[hn++%hist.length]=e; float[] h=Arrays.copyOf(hist,Math.min(hn,hist.length)); Arrays.sort(h);
      float hi=h[(int)(h.length*.9)],lo=Math.min(h[(int)(h.length*.05)],hi-12); if(e>lo+Math.max(4,(hi-lo)*RISE)){ if(start<0) start=Math.max(0,cell*CELL-EDGE); quiet=0; } else if(start>=0&&++quiet>=PAUSE){ shut=(cell+1)*CELL; cell++; break; } }
    if(start<0){ synchronized(lock){ if(len>RATE) shift(len-RATE/2); } return; } // nobody is speaking: keep the last half second only
    int to=shut>0?Math.min(shut,x.length):x.length; if(to-start<WIN*3){ if(shut>0) close(to); return; }
    byte[] q=look(x,start,to); boolean said=false; int sep=-1,t=q.length/N; for(int i=0;i<t;i++){ int k=0; for(int c=1;c<N;c++) if((q[i*N+c]&255)<(q[i*N+k]&255)) k=c; if(k!=0&&k!=SEP) said=true; if(k==SEP&&said&&i>=75&&i<t-50) sep=i; }
    if(shut>0||end){ if(said) out.heard(q,true); close(to); if(shut>0) synchronized(lock){ seen=Math.min(seen,Math.max(0,len-RATE/5)); } return; }
    if(to-start>LONG&&sep>0){ out.heard(Arrays.copyOf(q,(sep+1)*N),true); int cut=start+sep*4*HOP; synchronized(lock){ shift(cut); start=0; } return; }
    if(said) out.heard(q,false); }
  private void close(int cut){ start=-1; quiet=0; synchronized(lock){ shift(cut); } }
  /** The piece from a to b, with half a second of nothing after it: the model was taught on whole ayahs, which end in quiet. */
  private byte[] look(float[] x,int a,int b) throws Exception { int n=b-a+RATE/2; float[] y=new float[n]; System.arraycopy(x,a,y,0,b-a); int f=(n+HOP/2)/HOP; float[] p=net.run(frames(y,f,b-a,a),f); byte[] q=new byte[p.length/N*N]; for(int i=0;i<q.length;i++) q[i]=(byte)Math.max(0,Math.min(255,Math.round(-p[i]*16))); return q; }
  // ---- log-mel features, the same as Kaldi's, which the model was trained on
  static final float[] HANN=new float[WIN]; static final int[] FROM=new int[MEL]; static final float[][] W=new float[MEL][]; static final double[] COS=new double[FFT/2],SIN=new double[FFT/2];
  static double mel(double f){ return 1127*Math.log(1+f/700); }
  static { for(int i=0;i<WIN;i++) HANN[i]=(float)Math.pow(.5-.5*Math.cos(2*Math.PI*i/(WIN-1)),.85); for(int i=0;i<FFT/2;i++){ COS[i]=Math.cos(2*Math.PI*i/FFT); SIN[i]=-Math.sin(2*Math.PI*i/FFT); }
    double lo=mel(20),hi=mel(RATE/2-400),d=(hi-lo)/(MEL+1); for(int b=0;b<MEL;b++){ double l=lo+b*d,c=l+d,r=c+d; int a=-1,z=-1; float[] t=new float[FFT/2]; for(int i=0;i<FFT/2;i++){ double m=mel(i*(double)RATE/FFT); if(m>l&&m<r){ t[i]=(float)(m<=c?(m-l)/(c-l):(r-m)/(r-c)); if(a<0) a=i; z=i; } } FROM[b]=Math.max(0,a); W[b]=a<0?new float[0]:Arrays.copyOfRange(t,a,z+1); } }
  private final double[] re=new double[FFT],im=new double[FFT];
  private float[] frames(float[] x,int f,int real,int a){ if(from!=a){ from=a; done=0; } if(feat.length<f*MEL) feat=Arrays.copyOf(feat,Math.max(f*MEL,feat.length*2)); for(int i=done;i<f;i++) frame(x,i); done=Math.max(0,Math.min(f,(real-WIN/2-HOP/2)/HOP)); return Arrays.copyOf(feat,f*MEL); }
  private void frame(float[] x,int f){ int s=HOP*f+HOP/2-WIN/2,n=x.length; double sum=0; for(int i=0;i<WIN;i++){ int k=s+i; while(k<0||k>=n) k=k<0?-k-1:2*n-1-k; re[i]=x[k]; sum+=re[i]; } sum/=WIN;
    for(int i=0;i<WIN;i++) re[i]-=sum; for(int i=WIN-1;i>0;i--) re[i]-=.97*re[i-1]; re[0]-=.97*re[0]; for(int i=0;i<WIN;i++) re[i]*=HANN[i]; Arrays.fill(re,WIN,FFT,0); Arrays.fill(im,0); fft();
    for(int b=0;b<MEL;b++){ double e=0; float[] w=W[b]; for(int i=0;i<w.length;i++){ int k=FROM[b]+i; e+=w[i]*(re[k]*re[k]+im[k]*im[k]); } feat[f*MEL+b]=(float)Math.log(Math.max(e,1.1920929e-7)); } }
  private void fft(){ for(int i=1,j=0;i<FFT;i++){ int b=FFT>>1; for(;(j&b)!=0;b>>=1) j^=b; j^=b; if(i<j){ double t=re[i]; re[i]=re[j]; re[j]=t; } }
    for(int l=2;l<=FFT;l<<=1) for(int i=0;i<FFT;i+=l) for(int k=0,h=l/2;k<h;k++){ double c=COS[k*(FFT/l)],s=SIN[k*(FFT/l)],a=re[i+k+h]*c-im[i+k+h]*s,b=re[i+k+h]*s+im[i+k+h]*c; re[i+k+h]=re[i+k]-a; im[i+k+h]=im[i+k]-b; re[i+k]+=a; im[i+k]+=b; } }
}
