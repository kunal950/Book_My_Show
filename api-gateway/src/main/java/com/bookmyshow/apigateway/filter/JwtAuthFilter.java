package com.bookmyshow.apigateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validates the JWT on every request (except public paths) and
 * forwards the user identity to downstream services as headers.
 * X-User-Id, X-User-Email
 */


@Component
@Slf4j
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final SecretKey key;

    public JwtAuthFilter(@Value("${jwt.secret}") String secret){
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        String path = request.getPath().value();

        // Block external access to internal seat service endpoints
        if(path.startsWith("/api/v1/seats/internal/")){
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        // Never trust identity headers coming from the client
        ServerHttpRequest cleaned = request.mutate()
                .headers(h -> {
                    h.remove("X-User-Id");
                    h.remove("X-User-Email");
                })
                .build();

        if(isPublic(request)){
            return chain.filter(exchange.mutate().request(cleaned).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if(authHeader == null || !authHeader.startsWith("Bearer ")){
            return unauthorized(exchange);
        }

        String token = authHeader.substring(7);

        try{
            Claims claims = Jwts.parser()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();

            ServerHttpRequest withUser = cleaned.mutate()
                    .header("X-User-Id", claims.getSubject())
                    .header("X-User-Email", String.valueOf(claims.get("email")))
                    .build();

            return chain.filter(exchange.mutate().request(withUser).build());

        }
        catch (Exception e){
            log.warn("Invalid JWT: {}", e.getMessage());
            return unauthorized(exchange);
        }
    }


    private Mono<Void> unauthorized(ServerWebExchange exchange){
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private boolean isPublic(ServerHttpRequest request){
        String path = request.getPath().value();
        HttpMethod method = request.getMethod();

        if(HttpMethod.OPTIONS.equals(method)) return true;
        if(path.startsWith("/api/v1/users/register") || path.startsWith("/api/v1/users/login")) return true;
        if(HttpMethod.GET.equals(method)
                     && (path.startsWith("/api/v1/movies") || path.startsWith("/api/v1/seats/show"))) return true;

        return false;
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
