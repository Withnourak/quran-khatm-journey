import java.nio.file.*;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
/** Build tool: makes Java 17 class files fit for old Android. Takes out methods that contain invokedynamic (here: only ones that print),
    and opens private members to their package, which is how nested classes reached each other before Java 11. */
class Trim { public static void main(String[] a) throws Exception { Object[] L=Files.walk(Paths.get(a[0])).filter(p->p.toString().endsWith(".class")).toArray();
  for(Object o:L){ Path p=(Path)o; byte[] b=Files.readAllBytes(p); final Set<String> bad=new HashSet<>();
    new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM8){ public MethodVisitor visitMethod(int f,final String n,final String d,String s,String[] e){ return new MethodVisitor(Opcodes.ASM8){ public void visitInvokeDynamicInsn(String x,String y,Handle h,Object... z){ bad.add(n+d); }}; }},0);
    ClassWriter w=new ClassWriter(0); final int P=Opcodes.ACC_PRIVATE;
    new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM8,w){
      public void visit(int v,int f,String n,String s,String u,String[] i){ super.visit(52,f,n,s,u,i); } public void visitNestHost(String h){} public void visitNestMember(String m){}
      public FieldVisitor visitField(int f,String n,String d,String s,Object v){ return super.visitField(f&~P,n,d,s,v); }
      public MethodVisitor visitMethod(int f,String n,String d,String s,String[] e){ if(bad.contains(n+d)||n.startsWith("lambda$")) return null; boolean m=(f&P)!=0&&(f&Opcodes.ACC_STATIC)==0&&n.charAt(0)!='<'; return super.visitMethod(m?f&~P|Opcodes.ACC_FINAL:f&~P,n,d,s,e); }},0);
    Files.write(p,w.toByteArray()); if(!bad.isEmpty()) System.out.println("trimmed "+p.getFileName()+" "+bad); } } }
