package com.echomigrant.service;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import com.echomigrant.security.LimiteurFrequence;
import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.dto.auth.ChangementMotDePasseRequest;
import com.echomigrant.dto.auth.LoginRequest;
import com.echomigrant.dto.auth.RegisterRequest;
import com.echomigrant.dto.auth.SessionOuverte;
import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.BadRequestException;
import com.echomigrant.exception.ResourceNotFoundException;
import com.echomigrant.repository.RoleRepository;
import com.echomigrant.repository.UtilisateurRepository;
import com.echomigrant.security.LimiteurConnexions;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SessionService sessionService;
    private final LimiteurConnexions limiteurConnexions;
    private final LimiteurFrequence limiteurFrequence;
    private final JetonEmailService jetonEmailService;

    @Value("${app.limites.inscription-par-ip}")
    private int maxInscriptionsParIp;

    /**
     * Inscription publique : toujours « lecteur », adresse à confirmer par le lien envoyé (sans ça, pas de
     * commentaire). Limitée par adresse IP contre la création de comptes en masse.
     */
    @Transactional
    public SessionOuverte register(RegisterRequest request, String ip) {
        limiteurFrequence.consommer("inscription", "ip:" + ip, maxInscriptionsParIp, Duration.ofHours(1),
            "Trop d'inscriptions depuis cette adresse. Réessayez dans une heure.");
        if (utilisateurRepository.existsByEmail(request.email())) {
            throw new BadRequestException("Un compte existe déjà avec cet email");
        }

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(request.nom());
        utilisateur.setPrenom(request.prenom());
        utilisateur.setEmail(request.email());
        utilisateur.setPassword(passwordEncoder.encode(request.password()));

        // Toujours "lecteur" : seul un admin peut attribuer un rôle éditorial ou admin.
        Role role = roleRepository.findByNomIgnoreCase(Role.LECTEUR)
            .orElseThrow(() -> new IllegalStateException("Rôle par défaut 'lecteur' manquant en base"));

        Set<Role> roles = new HashSet<>();
        roles.add(role);
        utilisateur.setRoles(roles);
        utilisateur.setEmailVerifie(false);
        utilisateur = utilisateurRepository.save(utilisateur);
        jetonEmailService.envoyerVerification(utilisateur);
        return ouvrirSession(utilisateur);
    }

    /**
     * @param ip adresse du client, pour limiter les tentatives (voir LimiteurConnexions). Après trop
     *           d'échecs, même le bon mot de passe est refusé (429) jusqu'à la fin du blocage.
     */
    public SessionOuverte login(LoginRequest request, String ip) {
        limiteurConnexions.verifier(request.email(), ip);
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
            );
        } catch (Exception e) {
            limiteurConnexions.enregistrerEchec(request.email(), ip);
            throw new BadCredentialsException("Identifiants invalides");
        }
        limiteurConnexions.enregistrerSucces(request.email(), ip);

        Utilisateur utilisateur = utilisateurRepository.findByEmail(request.email())
            .orElseThrow(() -> new BadCredentialsException("Identifiants invalides"));

        return ouvrirSession(utilisateur);
    }

    private SessionOuverte ouvrirSession(Utilisateur utilisateur) {
        return sessionService.ouvrir(utilisateur);
    }

    /**
     * Vérifie le mot de passe actuel avant d'enregistrer le nouveau (haché en BCrypt).
     * Erreur en 400 et non 401 : l'utilisateur est bien connecté, c'est sa saisie qui est fausse
     * (et un 401 provoquerait sa déconnexion côté front).
     * Toutes les sessions de l'utilisateur sont ensuite fermées, et une nouvelle est ouverte pour lui.
     */
    @Transactional
    public SessionOuverte changerMotDePasse(Long utilisateurId, ChangementMotDePasseRequest request) {
        Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
            .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));

        if (!passwordEncoder.matches(request.motDePasseActuel(), utilisateur.getPassword())) {
            throw new BadRequestException("Mot de passe actuel incorrect");
        }
        if (request.motDePasseActuel().equals(request.nouveauMotDePasse())) {
            throw new BadRequestException("Le nouveau mot de passe doit être différent de l'actuel");
        }
        utilisateur.setPassword(passwordEncoder.encode(request.nouveauMotDePasse()));
        sessionService.fermerToutes(utilisateur.getId());
        return sessionService.ouvrir(utilisateur);
    }
}
