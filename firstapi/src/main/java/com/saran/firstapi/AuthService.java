package com.saran.firstapi;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder){
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean usernameExists(String username){
        return userRepository.existsByUsername(username);
    }

    public AppUser registeruser(RegisterRequest request){
        String hashedPassword = passwordEncoder.encode(request.password());
        AppUser newUser = new AppUser(request.username(), hashedPassword, "USER");
        return userRepository.save(newUser);
    }
}
