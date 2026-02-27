package com.tyss.data.workbench.be.utils;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

public class AESUtil {

    private static final String AES_KEY = "sQmVgnCuy7rMMK5pIpv3pV8pJ1WZsGZ4hze+X0H7xSQ="; // same as frontend

    public static String decrypt(String encrypted) throws Exception {

        byte[] decoded = Base64.getDecoder().decode(encrypted);

        byte[] iv = new byte[16];
        byte[] cipherBytes = new byte[decoded.length - 16];

        System.arraycopy(decoded, 0, iv, 0, 16);
        System.arraycopy(decoded, 16, cipherBytes, 0, cipherBytes.length);

        IvParameterSpec ivSpec = new IvParameterSpec(iv);
        SecretKeySpec keySpec = new SecretKeySpec(Base64.getDecoder().decode(AES_KEY), "AES");

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);

        return new String(cipher.doFinal(cipherBytes));
    }
}
