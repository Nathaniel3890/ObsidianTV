package io.github.sabopura.violatv.ads;

import app.morphe.patcher.patch.BytecodePatchContext;
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import java.util.*;

/**
 * Checked against Twitch 32.5.0 (3205006) and 32.6.0_BETA (13206001). Replace only the existing enum-to-string
 * call immediately before the live query's params. Both registers are already live.
 * Preserve the original move-result, branches, locals and null checks. Never edit
 * the enum itself, account handling, query text, VOD requests or master URLs.
 */
public final class LiveOpeningPatch {
    private static final String STR="Ljava/lang/String;";
    private static final String STABLE="Le180;", BETA="Lr680;";
    private static final String TARGET="Lio/github/sabopura/violatv/ads/QualityOpening;";
    private static boolean call(Instruction op, String owner, String name, String result, String... args){
        if(!(op instanceof ReferenceInstruction))return false;
        Object ref=((ReferenceInstruction)op).getReference();
        if(!(ref instanceof MethodReference))return false;
        MethodReference method=(MethodReference)ref;
        return owner.equals(method.getDefiningClass()) && name.equals(method.getName()) &&
                result.equals(method.getReturnType()) && Arrays.asList(args).equals(method.getParameterTypes());
    }
    // Obfuscated owner/name by themselves are insufficient. Verify the params,
    // query, channel and player register together. An unknown build passes through.
    private static void insert(BytecodePatchContext context,String type,String method,int regs,
                               int player,int channel,String playerType,boolean preload,String entry,String... args){
        if(context.classDefByOrNull(type)==null)return;
        boolean beta=BETA.equals(playerType);
        String paramsType=beta?"Lq6t;":"Lcat;";
        for(MutableMethod m:context.mutableClassDefBy(type).getMethods()){
            if(!m.getName().equals(method) || !Arrays.asList(args).equals(m.getParameterTypes()) ||
                    !"Ljava/lang/Object;".equals(m.getReturnType()))continue;
            MutableMethodImplementation impl=m.getImplementation();
            if(impl==null || impl.getRegisterCount()!=regs)return;
            List<BuilderInstruction> ops=impl.getInstructions();
            int idx=-1,params=-1,query=-1,paramReg=-1;
            for(int i=0;i<ops.size();i++){
                Instruction op=ops.get(i);
                if(!(op instanceof FiveRegisterInstruction))continue;
                FiveRegisterInstruction in=(FiveRegisterInstruction)op;
                if(op.getOpcode()==Opcode.INVOKE_VIRTUAL && call(op,playerType,"toString",STR)){
                    if(idx!=-1 || in.getRegisterC()!=player || in.getRegisterCount()!=1 ||
                       i+1>=ops.size() || ops.get(i+1).getOpcode()!=Opcode.MOVE_RESULT_OBJECT ||
                       ((OneRegisterInstruction)ops.get(i+1)).getRegisterA()!=player)return;
                    idx=i;
                }else if(op.getOpcode()==Opcode.INVOKE_DIRECT && call(op,paramsType,"<init>","V",beta?"Le2s;":"Lq5s;",STR,"I")){
                    if(params!=-1 || in.getRegisterE()!=player)return;
                    params=i;paramReg=in.getRegisterC();
                }else if(op.getOpcode()==Opcode.INVOKE_DIRECT && (preload?
                   call(op,beta?"Lcl30;":"Lsp30;","<init>","V",STR,paramsType,beta?"Lc2s;":"Lo5s;"):
                   call(op,beta?"Lm010;":"Lq310;","<init>","V",STR,paramsType))){
                    if(query!=-1 || in.getRegisterD()!=channel || in.getRegisterE()!=paramReg)return;
                    query=i;
                }
            }
            if(idx<0 || params<=idx || query<=params || query-idx>28)return;
            ImmutableMethodReference ref=new ImmutableMethodReference(TARGET,entry,Arrays.asList(STR,"Ljava/lang/Object;"),STR);
            impl.replaceInstruction(idx,new BuilderInstruction35c(Opcode.INVOKE_STATIC,2,channel,player,0,0,0,ref));
            return;
        }
    }
    public static void apply(BytecodePatchContext context){
        insert(context,"Lnx3;","call",19,1,5,STABLE,false,"direct");
        insert(context,"Ln3o;","a",10,8,7,STABLE,false,"live",STR,STABLE,"Ly1a;");
        insert(context,"Lrb0;","a",15,0,12,STABLE,true,"preload",STR,STR,"Ly1a;");
        insert(context,"Lay3;","call",19,1,5,BETA,false,"direct");
        insert(context,"Lq5o;","a",10,8,7,BETA,false,"live",STR,BETA,"Lk3a;");
        insert(context,"Lzb0;","a",15,0,12,BETA,true,"preload",STR,STR,"Lk3a;");
    }
}
