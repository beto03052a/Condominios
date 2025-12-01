package com.example.backendas.security;

import io.github.cdimascio.dotenv.Dotenv;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    private Key key;

    @PostConstruct
    public void initKey() {
        // 1. PRIMERO: Intentar cargar desde Variables de Entorno (Render / Producción)
        String secret = System.getenv("JWT_SECRET");

        // 2. SEGUNDO: Si no hay variable de entorno, intentar cargar desde .env (Local)
        if (secret == null || secret.isBlank()) {
            try {
                Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
                secret = dotenv.get("JWT_SECRET");
            } catch (Exception ignored) {
                // Ignoramos error si no existe .env, ya que en Render no existirá
            }
        }

        // 3. Validación final
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("❌ CRÍTICO: No se encontró JWT_SECRET en variables de entorno ni en .env");
        }

        // 4. Generar la llave (Usamos UTF_8 para aceptar texto plano como clave)
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);

        // Validación de seguridad (HMAC-SHA512 requiere claves largas)
        // Nota: Si tu clave es corta, esto lanzará error. Asegúrate que en Render tu clave sea larga.
        this.key = Keys.hmacShaKeyFor(keyBytes);

        System.out.println("✅ JWT_SECRET cargada correctamente en modo: " + (System.getenv("JWT_SECRET") != null ? "NUBE (Env)" : "LOCAL (.env)"));
    }

    private Key getSignInKey() {
        if (key == null) {
            initKey();
        }
        return key;
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignInKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public String generateToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", userDetails.getAuthorities());

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(userDetails.getUsername())
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + 24 * 60 * 60 * 1000)) // 24 horas
                .signWith(getSignInKey(), SignatureAlgorithm.HS512)
                .compact();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }
}