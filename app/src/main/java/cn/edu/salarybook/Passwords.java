// Passwords.java  为每个账户生成独立的随机盐，并校验登录密码。
package cn.edu.salarybook;

import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Passwords {
    private static final int ROUNDS = 120_000;

    private static byte[] derive(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ROUNDS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("设备无法校验密码", e);
        } finally {
            spec.clearPassword();
        }
    }

    static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.encodeToString(salt, Base64.NO_WRAP) + "." +
                Base64.encodeToString(derive(password, salt), Base64.NO_WRAP);
    }

    static boolean matches(String password, String stored) {
        int split = stored.indexOf('.');
        byte[] salt = Base64.decode(stored.substring(0, split), Base64.NO_WRAP);
        byte[] expected = Base64.decode(stored.substring(split + 1), Base64.NO_WRAP);
        return MessageDigest.isEqual(expected, derive(password, salt));
    }
}
