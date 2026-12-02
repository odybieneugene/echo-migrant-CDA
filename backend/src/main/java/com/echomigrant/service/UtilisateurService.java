package com.echomigrant.service;

import com.echomigrant.dto.CreationUtilisateurRequest;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.BadRequestException;
import com.echomigrant.exception.ResourceNotFoundException;
import com.echomigrant.repository.ArticleRepository;
import com.echomigrant.repository.CommentaireRepository;
import com.echomigrant.repository.RoleRepository;
import com.echomigrant.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Administration des comptes (réservée à l'admin, voir UtilisateurController).
 * Garde-fous : un admin ne peut ni se retirer son rôle admin ni supprimer son propre compte,
 * et il reste toujours au moins un administrateur.
 */
@Service
@RequiredArgsConstructor
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final CommentaireRepository commentaireRepository;
    private final ArticleRepository articleRepository;

    @Value("${app.uploads.base-url}")
    private String uploadsBaseUrl;

    /** Liste de l'admin, page par page (recherche dans le nom et l'email, filtre par rôle). */
    @Transactional(readOnly = true)
    public PageResponse<UtilisateurDto> rechercher(String recherche, String role, PageRequest pagination) {
        String motif = recherche == null || recherche.isBlank()
            ? null : "%" + recherche.trim().toLowerCase(Locale.ROOT) + "%";
        String nomRole = role == null || role.isBlank() ? null : role.trim().toLowerCase(Locale.ROOT);
        return PageResponse.from(utilisateurRepository.rechercher(motif, nomRole, pagination).map(this::dto));
    }

    @Transactional(readOnly = true)
    public UtilisateurDto findById(Long id) {
        return dto(getOrThrow(id));
    }

    /**
     * Crée le compte de quelqu'un d'autre (sans inscription de sa part), avec le rôle choisi par l'admin
     * et un mot de passe de départ, haché comme à l'inscription.
     */
    @Transactional
    public UtilisateurDto create(CreationUtilisateurRequest request) {
        String email = request.email().trim();
        if (utilisateurRepository.existsByEmail(email)) {
            throw new BadRequestException("Un compte existe déjà avec cet email");
        }
        Role role = roleRepository.findByNomIgnoreCase(request.role().trim())
            .orElseThrow(() -> new BadRequestException("Rôle inconnu : " + request.role()));

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(request.nom().trim());
        utilisateur.setPrenom(request.prenom().trim());
        utilisateur.setEmail(email);
        utilisateur.setPassword(passwordEncoder.encode(request.password()));
        utilisateur.setRoles(new HashSet<>(Set.of(role)));
        return dto(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public UtilisateurDto updateRoles(Long id, Set<String> nomsRoles, Utilisateur adminConnecte) {
        Utilisateur cible = getOrThrow(id);

        Set<Role> nouveauxRoles = new HashSet<>();
        for (String nom : nomsRoles) {
            nouveauxRoles.add(roleRepository.findByNomIgnoreCase(nom.trim())
                .orElseThrow(() -> new BadRequestException("Rôle inconnu : " + nom)));
        }

        boolean perdAdmin = cible.hasRole(Role.ADMIN)
            && nouveauxRoles.stream().noneMatch(r -> r.getNom().equalsIgnoreCase(Role.ADMIN));
        if (perdAdmin) {
            if (cible.getId().equals(adminConnecte.getId())) {
                throw new BadRequestException("Vous ne pouvez pas retirer votre propre rôle administrateur");
            }
            verifierQuIlResteUnAutreAdmin();
        }

        cible.setRoles(nouveauxRoles);
        return dto(utilisateurRepository.save(cible));
    }

    @Transactional
    public void delete(Long id, Utilisateur adminConnecte) {
        Utilisateur cible = getOrThrow(id);
        if (cible.getId().equals(adminConnecte.getId())) {
            throw new BadRequestException("Vous ne pouvez pas supprimer votre propre compte");
        }
        if (cible.hasRole(Role.ADMIN)) {
            verifierQuIlResteUnAutreAdmin();
        }
        supprimer(cible);
    }

    /**
     * Suppression de son propre compte (RGPD), mot de passe redemandé. Le dernier administrateur ne
     * peut pas partir : il doit d'abord nommer un autre admin.
     */
    @Transactional
    public void supprimerSonCompte(Long id, String motDePasse) {
        Utilisateur moi = getOrThrow(id);
        if (!passwordEncoder.matches(motDePasse, moi.getPassword())) {
            // 400 et non 401 : la personne est connectée, c'est sa saisie qui est fausse
            throw new BadRequestException("Mot de passe incorrect");
        }
        if (moi.hasRole(Role.ADMIN)) {
            verifierQuIlResteUnAutreAdmin();
        }
        supprimer(moi);
    }

    /**
     * Les commentaires de la personne sont supprimés ; ses articles restent, sans auteur. Les
     * contraintes PostgreSQL (ON DELETE CASCADE / SET NULL) le feraient aussi : c'est fait ici
     * explicitement pour ne pas en dépendre (la base H2 des tests ne les a pas).
     */
    private void supprimer(Utilisateur cible) {
        commentaireRepository.supprimerDeLUtilisateur(cible.getId());
        articleRepository.retirerAuteur(cible.getId());
        articleRepository.retirerCoRedacteur(cible.getId());
        utilisateurRepository.delete(cible);
        fileStorageService.deleteImage(cible.getPhoto());
    }

    /**
     * Remplace la photo de profil (la sienne depuis "Mon compte", ou celle de n'importe qui pour l'admin).
     * L'ancienne photo est supprimée du disque.
     */
    @Transactional
    public UtilisateurDto changerPhoto(Long id, MultipartFile photo) {
        Utilisateur cible = getOrThrow(id);
        String ancienne = cible.getPhoto();
        cible.setPhoto(fileStorageService.storePhotoProfil(photo));
        UtilisateurDto resultat = dto(utilisateurRepository.save(cible));
        fileStorageService.deleteImage(ancienne);
        return resultat;
    }

    /** Retire la photo : l'avatar à initiales s'affiche à la place. */
    @Transactional
    public UtilisateurDto retirerPhoto(Long id) {
        Utilisateur cible = getOrThrow(id);
        String ancienne = cible.getPhoto();
        cible.setPhoto(null);
        UtilisateurDto resultat = dto(utilisateurRepository.save(cible));
        fileStorageService.deleteImage(ancienne);
        return resultat;
    }

    private UtilisateurDto dto(Utilisateur utilisateur) {
        return UtilisateurDto.from(utilisateur, uploadsBaseUrl);
    }

    // Défense en profondeur : l'admin connecté compte déjà pour un, mais la règle reste vraie
    // même si le contrôle "pas soi-même" venait à changer (ou en cas de requêtes concurrentes).
    private void verifierQuIlResteUnAutreAdmin() {
        if (utilisateurRepository.countByRoles_NomIgnoreCase(Role.ADMIN) <= 1) {
            throw new BadRequestException("Il doit rester au moins un administrateur");
        }
    }

    private Utilisateur getOrThrow(Long id) {
        return utilisateurRepository.findById(id)
            .orElseThrow(() -> ResourceNotFoundException.of("Utilisateur", id));
    }
}
