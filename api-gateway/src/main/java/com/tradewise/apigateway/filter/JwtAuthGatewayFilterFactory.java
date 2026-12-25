package com.tradewise.apigateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
@Slf4j
public class JwtAuthGatewayFilterFactory extends AbstractGatewayFilterFactory<Object> {

    private static final String USER_ID_HEADER = "X-User-Id";

    @Value("${jwt.secret}")
    private String secretKey;

    public JwtAuthGatewayFilterFactory() {
        super(Object.class);
    }


    @Override
    public GatewayFilter apply(Object config) {
        return (exchange, chain) -> {


            ServerHttpRequest request = exchange.getRequest();
            String path = request.getPath().toString();

            if (isPublicEndpoint(path)) {

                log.debug("Public endpoint - skipping JWT : {}",path);
                return chain.filter(exchange);
            }


            if (path.contains("/internal/")) {
                return unauthorizedResponse(exchange, "Internal endpoints are not available through the API gateway");
            }


            String authHeader = request.getHeaders().getFirst("Authorization");

            if(authHeader == null || !authHeader.startsWith("Bearer ")){
                log.warn("Invalid Authorization format header");
                return unauthorizedResponse(exchange, "Authorization header is missing or invalid");
            }


            String token = authHeader.substring(7);

            try {
                Claims claims = Jwts.parser()
                        .verifyWith(getSignInKey())
                        .build()
                        .parseSignedClaims(token)
                        .getPayload();

                String userId = claims.get("userId", String.class);
                String email = claims.getSubject();

                log.debug("userId : {} email : {}",userId,email);

                if (userId == null || userId.isBlank()) {
                    return unauthorizedResponse(exchange, "Token does not contain a user ID");
                }

                ServerHttpRequest modifiedRequest = request
                        .mutate()
                        .header(USER_ID_HEADER, userId)
                        .build();

                return chain.filter(exchange.mutate().request(modifiedRequest).build());

            }
            catch (JwtException | IllegalArgumentException e) {

                log.warn("Invalid JWT Token : {}",e.getMessage());
                return unauthorizedResponse(exchange, "Invalid or expired token");
            }
        };
    }

    private boolean isPublicEndpoint(String path){

        return path.contains("/register") ||
                path.contains("/login") ||
                path.contains("/refresh") ||
                path.contains("/health") ||
                path.contains("/ws");
    }

    private Mono<Void> unauthorizedResponse(ServerWebExchange exchange, String message) {

        log.warn("Unauthorized : {}",message);

        exchange.getResponse()
                .setStatusCode(HttpStatus.UNAUTHORIZED);

        return exchange.getResponse().setComplete();
    }



    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
