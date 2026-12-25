package com.tradewise.userservice.service;

import com.tradewise.userservice.dto.AuthResponse;
import com.tradewise.userservice.dto.LoginRequest;
import com.tradewise.userservice.dto.RegisterRequest;
import com.tradewise.userservice.dto.RefreshTokenRequest;
import com.tradewise.userservice.dto.UserResponse;
import com.tradewise.userservice.entity.User;
import com.tradewise.userservice.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    @Value("${jwt.refresh-expiration}")
    private long refreshExpiration;


    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String USER_REGISTERED_TOPIC = "user.registered";

    public UserResponse getUserById(String userId){

        User user = userRepository.findById(userId)
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));

        return buildUserResponse(user);
    }



    public AuthResponse login(LoginRequest request){

        log.info("Login attempt : {}" , request.getEmail());

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if(!passwordEncoder.matches(request.getPassword(),user.getPassword())){
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED ,"Invalid email or password");
        }

        AuthResponse response = buildAuthResponse(user);

        log.info("user login successful : {}" , request.getEmail());

        return response;
    }

    public AuthResponse refresh(RefreshTokenRequest request) {
        try {
            var claims = Jwts.parser()
                    .verifyWith(getSignInKey())
                    .build()
                    .parseSignedClaims(request.getRefreshToken())
                    .getPayload();

            String userId = claims.get("userId", String.class);
            if (userId == null || userId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
            }

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
            return buildAuthResponse(user);
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token");
        }
    }




    public AuthResponse register(RegisterRequest request) {

        log.info("Registering user: {}", request.getEmail());


        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Email already registered"
            );
        }

            User user = new User();

            user.setEmail(request.getEmail());
            user.setFirstName(request.getFirstName());
            user.setLastName(request.getLastName());

            user.setPassword(
                    passwordEncoder.encode(request.getPassword())
            );

            user.setWalletBalance(
                    request.getInitialDeposit() != null
                            ? request.getInitialDeposit()
                            : BigDecimal.valueOf(10000)
            );

            User savedUser = userRepository.save(user);

            // Create Kafka event
            Map<String, Object> event = new HashMap<>();

            event.put("userId", savedUser.getId());
            event.put("email", savedUser.getEmail());
            event.put("firstName", savedUser.getFirstName());
            event.put("lastName", savedUser.getLastName());
            event.put("walletBalance", savedUser.getWalletBalance());

            // Publish Kafka event
            kafkaTemplate.send(
                    USER_REGISTERED_TOPIC,
                    savedUser.getId(),
                    event
            );


            // Build response
           AuthResponse response = buildAuthResponse(savedUser);

            log.info("User registered successfully: {}", savedUser.getId());

            return response;


    }

    @Transactional
    public UserResponse addFunds(String userId , BigDecimal amount){

        log.info("Adding funds in wallet of user : {}",userId);

        validateAmount(amount);
        User user = userRepository.findUserForUpdate(userId)
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User Not Found"
                ));

        user.setWalletBalance(
                user.getWalletBalance().add(amount)
        );

        User savedUser = userRepository.save(user);

        log.info("Funds added  : {} to user {}",amount ,userId);

        return buildUserResponse(savedUser);
    }


    @Transactional
    public UserResponse deductFunds(String userId , BigDecimal amount){

        log.info("Deduction funds in wallet of user : {}",userId);

        validateAmount(amount);
        User user = userRepository.findUserForUpdate(userId)
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User Not Found"
                ));
        if(user.getWalletBalance().compareTo(amount) < 0){
            throw new ResponseStatusException(
                 HttpStatus.UNPROCESSABLE_CONTENT,
                    "Insufficient wallet balance for this transaction."
            );
        }

        user.setWalletBalance(
                user.getWalletBalance().subtract(amount)
        );

        User savedUser = userRepository.save(user);

        log.info("Funds Deducted  : {} to user {}",amount ,userId);

        return buildUserResponse(savedUser);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be positive");
        }
    }

    private UserResponse buildUserResponse(User user){

        return UserResponse.builder()
                .email(user.getEmail())
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .walletBalance(user.getWalletBalance())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .build();

    }

    private AuthResponse buildAuthResponse(User savedUser){
        AuthResponse response = new AuthResponse();

        response.setEmail(savedUser.getEmail());
        response.setUserId(savedUser.getId());
        response.setTokenType("Bearer");
        response.setFirstName(savedUser.getFirstName());
        response.setLastName(savedUser.getLastName());
        response.setWalletBalance(savedUser.getWalletBalance());

        response.setAccessToken(
                generateAccessToken(savedUser.getId() , savedUser.getEmail())
        );
        response.setRefreshToken(
                generateRefreshToken(savedUser.getId())
        );

        return response;
    }

    private String generateAccessToken(String userId , String email){

        return Jwts.builder()
                .subject(email)
                .claim("userId",userId)
                .claim("email",email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(getSignInKey(),Jwts.SIG.HS256)
                .compact();
    }


    private String generateRefreshToken(String userId){
        return Jwts.builder()
                .subject(userId)
                .claim("userId",userId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + refreshExpiration))
                .signWith(getSignInKey(),Jwts.SIG.HS256)
                .compact();
                

    }

    private SecretKey getSignInKey(){

        byte[] bytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(bytes);
    }


}
