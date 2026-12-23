import java.nio.file.*;
import org.objectweb.asm.*;
/** Equivalent edits for the desktop JVM half of the Morphe bundle. */
public class Modify implements Opcodes {
    public static void main(String[] args)throws Exception{
        for(String path:args){
            Path file=Paths.get(path);
            ClassReader cr=new ClassReader(Files.readAllBytes(file));
            ClassWriter cw=new ClassWriter(cr,ClassWriter.COMPUTE_MAXS);
            cr.accept(new ClassVisitor(ASM9,cw){
                public MethodVisitor visitMethod(int a,String n,String d,String s,String[] x){
                    return new MethodVisitor(ASM9,super.visitMethod(a,n,d,s,x)){
                        public void visitTypeInsn(int op,String type){
                            super.visitTypeInsn(op,type);
                            if(path.endsWith("/CoreKt.class") && n.equals("<clinit>") &&
                                    op==CHECKCAST && type.equals("java/util/List")){
                                super.visitInsn(DUP);
                                super.visitMethodInsn(INVOKESTATIC,"io/github/sabopura/violatv/BetaTarget","add","(Ljava/util/List;)V",false);
                            }
                        }
                        public void visitInsn(int code){
                            if(code==ARETURN && path.endsWith("/ads/AdsKt.class") && n.equals("adsPatch$lambda$0$0") &&
                                d.equals("(Lapp/morphe/patcher/patch/BytecodePatchContext;)Lkotlin/Unit;")){
                                super.visitVarInsn(ALOAD,0);
                                super.visitMethodInsn(INVOKESTATIC,"io/github/sabopura/violatv/ads/LiveOpeningPatch","apply","(Lapp/morphe/patcher/patch/BytecodePatchContext;)V",false);
                            }
                            super.visitInsn(code);
                        }
                        public void visitLdcInsn(Object v){
                            if(v instanceof String)v=((String)v).replace("ViolaTV","ObsidianTV").replace("tv.twitch.android.app.violatv","tv.twitch.android.app.obsidiantv");
                            super.visitLdcInsn(v);
                        }
                        public void visitMethodInsn(int op,String owner,String name,String desc,boolean itf){
                            if(name.equals("placeDanmakuButton")&&desc.equals("(Lorg/w3c/dom/Document;)Z")){
                                super.visitInsn(DUP);
                                super.visitMethodInsn(INVOKESTATIC,"io/github/sabopura/violatv/danmaku/RefreshLayout","insert","(Lorg/w3c/dom/Document;)V",false);
                            }
                            super.visitMethodInsn(op,owner,name,desc,itf);
                            if(path.contains("/install/")&&name.equals("getDefaultOn")){
                                super.visitInsn(POP);super.visitInsn(ICONST_1);
                            }
                        }
                    };
                }
            },0);
            Files.write(file,cw.toByteArray());
        }
    }
}
