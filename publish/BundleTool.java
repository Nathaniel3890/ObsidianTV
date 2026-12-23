import app.morphe.patcher.patch.PatchBundleSignature;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import java.io.File;

/** Use Morphe's bundled signing and verification code for compatible releases.
 * Only a verified public key and fingerprint go to the console. */
public class BundleTool {
    public static void main(String[] args)throws Exception{
        if(args.length==2 && "key".equals(args[0])){
            Path path=Path.of(args[1]);
            byte[] b=new byte[32];
            new SecureRandom().nextBytes(b);
            Files.createFile(path,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            Files.writeString(path,Base64.getEncoder().encodeToString(b)+"\n");
            return;
        }
        if(args.length<2)throw new IllegalArgumentException("key <private path> | sign <bundle> [private path] | verify <bundle> [public path]");
        File file=new File(args[1]);
        PatchBundleSignature api=PatchBundleSignature.INSTANCE;
        if(args[0].equals("sign")){
            String privateKey=args.length>2?Files.readString(Path.of(args[2])):System.getenv("MORPHE_SIGNING_KEY");
            if(privateKey==null || privateKey.trim().isEmpty())throw new IllegalArgumentException("No signing key");
            api.sign(file,privateKey.trim());
        }else if(!args[0].equals("verify"))throw new IllegalArgumentException("Expected sign or verify");
        String key=api.verify(file);
        if(key==null)throw new IllegalStateException("Morphe signature missing");
        if(args[0].equals("verify") && args.length>2 && !key.equals(Files.readString(Path.of(args[2])).trim()))
            throw new IllegalStateException("Unexpected signing key");
        System.out.println(key);
        System.err.println("Verified by Morphe · "+api.fingerprint(key));
    }
}
