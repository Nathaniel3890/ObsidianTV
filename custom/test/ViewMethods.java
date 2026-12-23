import org.objectweb.asm.*;
public final class ViewMethods {
    public static void main(String[] args)throws Exception{
        new ClassReader(args.length==0?"android.view.View":args[0]).accept(new ClassVisitor(Opcodes.ASM9){
            public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
                if((access&(Opcodes.ACC_PUBLIC|Opcodes.ACC_PROTECTED))!=0)
                    System.out.println(".method inherited "+name+desc);
                return null;
            }
        },ClassReader.SKIP_CODE);
    }
}
