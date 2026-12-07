package ru.nodewatch.service;

import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.repository.AdministratorRepository;

@Service
public class AdministratorDetailsService implements UserDetailsService {
    private final AdministratorRepository repository;

    public AdministratorDetailsService(AdministratorRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) {
        var administrator = repository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return User.withUsername(administrator.getLogin()).password(administrator.getPasswordHash())
                .roles("ADMIN").build();
    }
}
