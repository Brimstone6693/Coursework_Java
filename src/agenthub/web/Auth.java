package agenthub.web;

import agenthub.db.Db;
import com.sun.net.httpserver.HttpExchange;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Аутентификация и сессии (БП-1).
 *
 * Пароль хранится как PBKDF2-хеш с солью. Сессии живут в памяти процесса:
 * для курсовой этого достаточно, при перезапуске все выходят из системы.
 */
public final class Auth {

    /** Идентификатор cookie -> id пользователя. */
    private static final Map<String, Integer> SESSIONS = new ConcurrentHashMap<String, Integer>();

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int ITERATIONS = 120000;

    private Auth() {
    }

    public static String startSession(int userId) {
        String sessionId = UUID.randomUUID().toString();
        SESSIONS.put(sessionId, Integer.valueOf(userId));
        return sessionId;
    }

    public static void stopSession(String sessionId) {
        if (sessionId != null) {
            SESSIONS.remove(sessionId);
        }
    }

    /** Текущий пользователь или null. */
    public static Map<String, Object> currentUser(HttpExchange exchange) throws Exception {
        String sessionId = Web.cookie(exchange);
        if (sessionId == null) {
            return null;
        }
        Integer userId = SESSIONS.get(sessionId);
        return userId == null ? null : Db.row("SELECT * FROM users WHERE id = ?", userId);
    }

    /** Проверяет вход: если пользователя нет, отправляет на /login и возвращает null. */
    public static Map<String, Object> requireUser(HttpExchange exchange, String path)
            throws Exception {
        Map<String, Object> user = currentUser(exchange);
        if (user == null) {
            Web.redirect(exchange, "/login?next=" + Web.enc(path));
        }
        return user;
    }

    public static boolean isAdmin(Map<String, Object> user) {
        return user != null && "ADMIN".equals(user.get("role"));
    }

    public static boolean isSeller(Map<String, Object> user) {
        return user != null && "SELLER".equals(user.get("role"));
    }

    public static boolean isVerifiedSeller(Map<String, Object> user) {
        return isSeller(user) && "APPROVED".equals(user.get("seller_verification_status"));
    }

    // ------------------------------------------------------------------ пароли

    public static String hashPassword(String password) throws Exception {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] key = pbkdf2(password, salt, ITERATIONS);
        return ITERATIONS + ":" + Base64.getEncoder().encodeToString(salt)
                + ":" + Base64.getEncoder().encodeToString(key);
    }

    public static boolean checkPassword(String password, String stored) {
        if (password == null || stored == null) {
            return false;
        }
        String[] parts = stored.split(":");
        if (parts.length != 3) {
            return false;
        }
        try {
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] expected = Base64.getDecoder().decode(parts[2]);
            byte[] actual = pbkdf2(password, salt, Integer.parseInt(parts[0]));
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations)
            throws Exception {
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return factory.generateSecret(spec).getEncoded();
    }
}
