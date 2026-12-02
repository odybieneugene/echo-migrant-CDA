package com.echomigrant.service;

import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.dto.auth.SessionOuverte;
import com.echomigrant.dto.auth.RegisterRequest;
import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.BadRequestException;
import com.echomigrant.repository.RoleRepository;
import com.echomigrant.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UtilisateurRepository utilisateurRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private SessionService sessionService;
    @Mock private com.echomigrant.security.LimiteurFrequence limiteurFrequence;
    @Mock private JetonEmailService jetonEmailService;

    @InjectMocks
    private AuthService authService;

    private Role lecteurRole;

    @BeforeEach
    void setUp() {
        lecteurRole = new Role(Role.LECTEUR, "Lecteur");
    }

    @Test
    void register_createsUserWithDefaultRole_andReturnsToken() {
        RegisterRequest request = new RegisterRequest("Bien Eugene", "Ody", "ody@example.com", "secret123");

        when(utilisateurRepository.existsByEmail(request.email())).thenReturn(false);
        when(roleRepository.findByNomIgnoreCase(Role.LECTEUR)).thenReturn(Optional.of(lecteurRole));
        when(passwordEncoder.encode(request.password())).thenReturn("hashed");
        when(utilisateurRepository.save(any(Utilisateur.class))).thenAnswer(inv -> {
            Utilisateur u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(sessionService.ouvrir(any(Utilisateur.class))).thenAnswer(inv -> new SessionOuverte(
            "fake-jwt-token", Instant.now(), "fake-refresh", Instant.now(), UtilisateurDto.from(inv.getArgument(0), "")));

        SessionOuverte response = authService.register(request, "203.0.113.1");

        assertThat(response.jetonAcces()).isEqualTo("fake-jwt-token");
        assertThat(response.user().email()).isEqualTo("ody@example.com");
        assertThat(response.user().roles()).contains(Role.LECTEUR);
        // Nouvelle inscription : adresse à confirmer, lien envoyé
        assertThat(response.user().emailVerifie()).isFalse();
        verify(jetonEmailService).envoyerVerification(any(Utilisateur.class));
        verify(utilisateurRepository).save(any(Utilisateur.class));
    }

    @Test
    void register_rejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Nom", "Prenom", "existe@example.com", "secret123");
        when(utilisateurRepository.existsByEmail(request.email())).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request, "203.0.113.1"))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("existe déjà");

        verify(utilisateurRepository, never()).save(any());
    }
}
