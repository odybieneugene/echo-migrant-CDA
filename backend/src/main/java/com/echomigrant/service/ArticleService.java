package com.echomigrant.service;

import java.util.Map;
import java.util.LinkedHashMap;
import jakarta.persistence.criteria.JoinType;
import com.echomigrant.dto.ArticleRequest;
import com.echomigrant.dto.ArticleResponse;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.exception.BadRequestException;
import com.echomigrant.entity.*;
import com.echomigrant.exception.ResourceNotFoundException;
import com.echomigrant.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ArticleService {

    /** Statuts lisibles par tout le monde via le lien direct (les archivés restent consultables). */
    private static final Set<String> STATUTS_PUBLICS = Set.of("publie", "archive");

    /** Statut donné à un article enregistré sans statut choisi. */
    private static final String STATUT_PAR_DEFAUT = "brouillon";

    private final ArticleRepository articleRepository;
    private final CategorieRepository categorieRepository;
    private final TypeArticleRepository typeArticleRepository;
    private final FormatRepository formatRepository;
    private final StatutRepository statutRepository;
    private final TagSeoRepository tagSeoRepository;
    private final FileStorageService fileStorageService;

    @Value("${app.uploads.base-url}")
    private String uploadsBaseUrl;

    @Transactional(readOnly = true)
    public List<ArticleResponse> findPublies(Integer limit) {
        Pageable pageable = limit != null ? PageRequest.of(0, limit) : Pageable.unpaged();
        return articleRepository.findAllPublies(pageable).stream().map(a -> ArticleResponse.from(a, uploadsBaseUrl)).toList();
    }

    /**
     * Articles publiés, page par page, du plus récent au plus ancien.
     * Chaque mot de {@code recherche} doit apparaître dans le titre ou le résumé (sans tenir compte
     * des accents ni des majuscules). Le tri secondaire par id rend l'ordre stable entre deux pages.
     */
    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> rechercherPublies(Long categorieId, String recherche, int page, int taille) {
        Specification<Article> spec = (root, query, cb) -> cb.equal(root.get("statut").get("nom"), "publie");
        if (categorieId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("categorie").get("id"), categorieId));
        }
        spec = spec.and(contientLesMots(recherche));
        Sort tri = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return PageResponse.from(articleRepository.findAll(spec, PageRequest.of(page, taille, tri))
            .map(a -> ArticleResponse.from(a, uploadsBaseUrl)));
    }

    /** « 100% » doit chercher le caractère %, pas « n'importe quoi » : on échappe les jokers de LIKE. */
    private static String echapperLike(String mot) {
        return mot.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Liste du dashboard, paginée côté serveur : tous les articles (brouillons compris), filtrés par
     * statut (sans statut = brouillon), par auteur (« mes articles ») et par texte (titre et résumé).
     */
    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> rechercherAdmin(String statut, boolean mesArticles, String recherche,
                                                         int page, int taille, Utilisateur utilisateur) {
        Specification<Article> spec = (root, query, cb) -> cb.conjunction();
        if (statut != null && !statut.isBlank()) {
            spec = spec.and(aLeStatut(statut.trim()));
        }
        if (mesArticles) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("utilisateur").get("id"), utilisateur.getId()));
        }
        spec = spec.and(contientLesMots(recherche));
        Sort tri = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return PageResponse.from(articleRepository.findAll(spec, PageRequest.of(page, taille, tri))
            .map(a -> ArticleResponse.from(a, uploadsBaseUrl)));
    }

    /**
     * Nombre d'articles par vue du dashboard (Tous, Mes articles, Publiés, Brouillons, Archivés) et
     * « brouillons à finir » pour la pastille du menu : tous pour admin et journaliste, les siens pour un rédacteur.
     */
    @Transactional(readOnly = true)
    public Map<String, Long> compteurs(Utilisateur utilisateur) {
        Specification<Article> miens = (root, query, cb) -> cb.equal(root.get("utilisateur").get("id"), utilisateur.getId());
        boolean relitTout = utilisateur.hasRole(Role.ADMIN) || utilisateur.hasRole(Role.JOURNALISTE);
        Map<String, Long> resultat = new LinkedHashMap<>();
        resultat.put("tous", articleRepository.count());
        resultat.put("moi", articleRepository.count(miens));
        for (String statut : List.of("publie", "brouillon", "archive")) {
            resultat.put(statut, articleRepository.count(aLeStatut(statut)));
        }
        resultat.put("brouillonsAFinir", relitTout ? resultat.get("brouillon")
            : articleRepository.count(miens.and(aLeStatut("brouillon"))));
        return resultat;
    }

    /** Statut donné ; « brouillon » inclut les articles sans statut (règle de l'API). */
    private static Specification<Article> aLeStatut(String statut) {
        return (root, query, cb) -> {
            var jointure = root.join("statut", JoinType.LEFT);
            var egal = cb.equal(jointure.get("nom"), statut);
            return STATUT_PAR_DEFAUT.equals(statut) ? cb.or(egal, cb.isNull(jointure.get("id"))) : egal;
        };
    }

    /** Tous les mots de la recherche dans le titre ou le résumé (sans accents ni majuscules). */
    private static Specification<Article> contientLesMots(String recherche) {
        Specification<Article> spec = (root, query, cb) -> cb.conjunction();
        if (recherche != null) {
            for (String mot : Article.normaliser(recherche).trim().split("\\s+")) {
                if (!mot.isEmpty()) {
                    String motif = "%" + echapperLike(mot) + "%";
                    spec = spec.and((root, query, cb) -> cb.like(root.get("texteRecherche"), motif, '\\'));
                }
            }
        }
        return spec;
    }

    @Transactional(readOnly = true)
    public List<ArticleResponse> findAllAdmin() {
        return articleRepository.findAllByOrderByCreatedAtDesc().stream().map(a -> ArticleResponse.from(a, uploadsBaseUrl)).toList();
    }

    /**
     * Détail d'un article pour la route publique GET /api/articles/{id}.
     * Un brouillon (ou un article sans statut) n'est visible que par l'équipe éditoriale ;
     * pour les autres on répond 404, sans révéler que l'article existe.
     */
    @Transactional(readOnly = true)
    public ArticleResponse findVisibleById(Long id, Utilisateur utilisateur) {
        return ArticleResponse.from(getVisibleOrThrow(id, utilisateur), uploadsBaseUrl);
    }

    /**
     * Renvoie l'article s'il est visible par cet utilisateur (null = visiteur anonyme),
     * sinon lève une 404. Réutilisé partout où un article est atteint par son id (commentaires…).
     */
    @Transactional(readOnly = true)
    public Article getVisibleOrThrow(Long id, Utilisateur utilisateur) {
        Article article = getOrThrow(id);
        if (!estVisiblePubliquement(article) && !estEditorial(utilisateur)) {
            throw ResourceNotFoundException.of("Article", id);
        }
        return article;
    }

    private static boolean estVisiblePubliquement(Article article) {
        return article.getStatut() != null && STATUTS_PUBLICS.contains(article.getStatut().getNom());
    }

    private static boolean estEditorial(Utilisateur utilisateur) {
        return utilisateur != null
            && (utilisateur.hasRole(Role.ADMIN) || utilisateur.hasRole(Role.JOURNALISTE) || utilisateur.hasRole(Role.REDACTEUR));
    }

    @Transactional
    public ArticleResponse create(ArticleRequest request, MultipartFile image, Utilisateur auteur) {
        Article article = new Article();
        applyRequest(article, request);
        article.setUtilisateur(auteur);

        if (image != null && !image.isEmpty()) {
            article.setImageCouverture(fileStorageService.storeImage(image));
        }

        if (Boolean.TRUE.equals(request.estEnVedette())) {
            retirerVedetteDesAutres(null); // le nouvel article n'a pas encore d'id
        }

        return ArticleResponse.from(articleRepository.save(article), uploadsBaseUrl);
    }

    @Transactional
    public ArticleResponse update(Long id, ArticleRequest request, MultipartFile image, Utilisateur utilisateurConnecte) {
        Article article = getOrThrow(id);
        verifierDroitDeModification(article, utilisateurConnecte);
        String ancienneImage = article.getImageCouverture();

        applyRequest(article, request);

        if (image != null && !image.isEmpty()) {
            article.setImageCouverture(fileStorageService.storeImage(image));
            fileStorageService.deleteImage(ancienneImage);
        }

        if (Boolean.TRUE.equals(request.estEnVedette())) {
            retirerVedetteDesAutres(id);
        }

        return ArticleResponse.from(articleRepository.save(article), uploadsBaseUrl);
    }

    /**
     * Change seulement le statut (actions groupées du dashboard : publier, passer en brouillon, archiver),
     * sans renvoyer tout l'article : le reste (contenu, tags, vedette, image) n'est pas touché.
     * Mêmes droits que la modification complète.
     */
    @Transactional
    public ArticleResponse changerStatut(Long id, String nomStatut, Utilisateur utilisateurConnecte) {
        Article article = getOrThrow(id);
        verifierDroitDeModification(article, utilisateurConnecte);
        article.setStatut(statutRepository.findByNomIgnoreCase(nomStatut.trim())
            .orElseThrow(() -> new BadRequestException("Statut inconnu : " + nomStatut)));
        return ArticleResponse.from(articleRepository.save(article), uploadsBaseUrl);
    }

    /**
     * Admin et journaliste modifient tous les articles ; un rédacteur seulement les siens.
     * (getId() sur la relation LAZY ne déclenche pas de requête : l'id est connu du proxy.)
     */
    private void verifierDroitDeModification(Article article, Utilisateur utilisateur) {
        if (utilisateur.hasRole(Role.ADMIN) || utilisateur.hasRole(Role.JOURNALISTE)) {
            return;
        }
        Utilisateur auteur = article.getUtilisateur();
        if (auteur == null || !auteur.getId().equals(utilisateur.getId())) {
            throw new AccessDeniedException("Un rédacteur ne peut modifier que ses propres articles");
        }
    }

    /**
     * Un seul article en vedette à la fois : retire la vedette à tous les autres.
     * idAGarder est exclu car, en mise à jour, l'article modifié est déjà marqué en vedette
     * (et Hibernate le flushe avant la requête, il remonterait donc dans le résultat).
     */
    private void retirerVedetteDesAutres(Long idAGarder) {
        articleRepository.findByEstEnVedetteTrue().stream()
            .filter(a -> !a.getId().equals(idAGarder))
            .forEach(a -> a.setEstEnVedette(false));
    }

    @Transactional
    public void delete(Long id) {
        Article article = getOrThrow(id);
        fileStorageService.deleteImage(article.getImageCouverture());
        articleRepository.delete(article);
    }

    private void applyRequest(Article article, ArticleRequest request) {
        article.setTitre(request.titre());
        article.setResume(request.resume());
        article.setContenu(request.contenu());
        article.setMetaTitre(request.metaTitre());
        article.setMetaDescription(request.metaDescription());
        article.setMetaKeywords(request.metaKeywords());
        if (request.estEnVedette() != null) {
            article.setEstEnVedette(request.estEnVedette());
        }

        if (request.categorieId() != null) {
            article.setCategorie(categorieRepository.findById(request.categorieId())
                .orElseThrow(() -> ResourceNotFoundException.of("Categorie", request.categorieId())));
        } else {
            article.setCategorie(null);
        }

        if (request.typeArticleId() != null) {
            article.setTypeArticle(typeArticleRepository.findById(request.typeArticleId())
                .orElseThrow(() -> ResourceNotFoundException.of("TypeArticle", request.typeArticleId())));
        } else {
            article.setTypeArticle(null);
        }

        if (request.formatId() != null) {
            article.setFormat(formatRepository.findById(request.formatId())
                .orElseThrow(() -> ResourceNotFoundException.of("Format", request.formatId())));
        } else {
            article.setFormat(null);
        }

        if (request.statutId() != null) {
            article.setStatut(statutRepository.findById(request.statutId())
                .orElseThrow(() -> ResourceNotFoundException.of("Statut", request.statutId())));
        } else if (article.getStatut() == null) {
            // Aucun statut choisi (création, ou ancien article resté sans statut) : c'est un brouillon.
            // Sans ça l'article restait à NULL, invisible du public mais affiché « — » dans le dashboard.
            article.setStatut(statutRepository.findByNomIgnoreCase(STATUT_PAR_DEFAUT)
                .orElseThrow(() -> new IllegalStateException("Statut « " + STATUT_PAR_DEFAUT + " » absent de la base")));
        }

        if (request.tagSeoIds() != null) {
            Set<TagSeo> tags = new HashSet<>(tagSeoRepository.findAllById(request.tagSeoIds()));
            article.setTagsSeo(tags);
        }
    }

    private Article getOrThrow(Long id) {
        return articleRepository.findById(id)
            .orElseThrow(() -> ResourceNotFoundException.of("Article", id));
    }
}
