import com.android.apksig.ApkVerifier;
import java.io.File;
import java.security.MessageDigest;
import java.util.HexFormat;

public class VerifySigner {
    public static void main(String[] args) throws Exception {
        var result = new ApkVerifier.Builder(new File(args[0])).build().verify();
        if (!result.isVerified() || result.getSignerCertificates().size() != 1) {
            throw new SecurityException("Expected one verified APK signer");
        }
        byte[] cert = result.getSignerCertificates().get(0).getEncoded();
        String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert));
        System.out.println("APK certificate SHA-256: " + actual);
        if (!actual.equalsIgnoreCase(args[1])) throw new SecurityException("scndoc certificate mismatch");
    }
}
