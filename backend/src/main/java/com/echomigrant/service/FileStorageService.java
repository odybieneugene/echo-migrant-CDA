package com.echomigrant.service;

import com.echomigrant.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_SIZE_BYTES = 4 * 1024 * 1024; // 4 Mo, comme la validation Laravel d'origine

    /** Photos de profil : formats courants seulement, reconnus à leur contenu (pas à leur nom). */
    private static final long PHOTO_MAX_OCTETS = 2 * 1024 * 1024; // 2 Mo

    private final Path uploadsDir;
    private final Path avatarsDir;

    public FileStorageService(@Value("${app.uploads.dir}") String uploadsDir) {
        this.uploadsDir = Path.of(uploadsDir, "images");
        this.avatarsDir = Path.of(uploadsDir, "avatars");
        try {
            Files.createDirectories(this.uploadsDir);
            Files.createDirectories(this.avatarsDir);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de créer le dossier d'upload : " + this.uploadsDir, e);
        }
    }

    /** Enregistre l'image de couverture et retourne son chemin relatif (à exposer via /uploads/**). */
    public String storeImage(MultipartFile file) {
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BadRequestException("L'image dépasse la taille maximale autorisée (4 Mo)");
        }
        byte[] contenu;
        try {
            contenu = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Image illisible");
        }
        // Le type est lu dans les premiers octets, pas dans le nom : un script renommé en .jpg est refusé
        String extension = extensionDApresContenu(contenu);
        if (extension == null) {
            throw new BadRequestException("Format d'image non supporté. Formats acceptés : JPG, PNG, GIF, WebP");
        }

        String filename = UUID.randomUUID() + "." + extension;
        try {
            Files.write(uploadsDir.resolve(filename), contenu);
        } catch (IOException e) {
            throw new IllegalStateException("Échec de l'enregistrement de l'image", e);
        }
        return "images/" + filename;
    }

    /**
     * Enregistre une photo de profil et retourne son chemin relatif ("avatars/<uuid>.<ext>").
     * Le type est déterminé par les premiers octets du fichier : un fichier renommé en .jpg
     * (script, HTML, SVG...) est refusé. Le nom du fichier envoyé n'est jamais réutilisé.
     */
    public String storePhotoProfil(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Aucune photo reçue");
        }
        if (file.getSize() > PHOTO_MAX_OCTETS) {
            throw new BadRequestException("La photo dépasse la taille maximale autorisée (2 Mo)");
        }
        byte[] contenu;
        try {
            contenu = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Photo illisible");
        }
        String extension = extensionPhotoDApresContenu(contenu);
        if (extension == null) {
            throw new BadRequestException("Format de photo non supporté. Formats acceptés : JPG, PNG, WebP");
        }
        String filename = UUID.randomUUID() + "." + extension;
        try {
            Files.write(avatarsDir.resolve(filename), contenu);
        } catch (IOException e) {
            throw new IllegalStateException("Échec de l'enregistrement de la photo", e);
        }
        return "avatars/" + filename;
    }

    /** Photo de profil : "jpg", "png" ou "webp" (pas de GIF animé en avatar). */
    static String extensionPhotoDApresContenu(byte[] o) {
        String extension = extensionDApresContenu(o);
        return "gif".equals(extension) ? null : extension;
    }

    /** "jpg", "png", "gif" ou "webp" selon la signature du fichier ; null pour tout autre contenu. */
    static String extensionDApresContenu(byte[] o) {
        if (o.length >= 3 && (o[0] & 0xFF) == 0xFF && (o[1] & 0xFF) == 0xD8 && (o[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (o.length >= 8 && (o[0] & 0xFF) == 0x89 && o[1] == 'P' && o[2] == 'N' && o[3] == 'G'
            && o[4] == 0x0D && o[5] == 0x0A && o[6] == 0x1A && o[7] == 0x0A) {
            return "png";
        }
        if (o.length >= 6 && o[0] == 'G' && o[1] == 'I' && o[2] == 'F' && o[3] == '8'
            && (o[4] == '7' || o[4] == '9') && o[5] == 'a') {
            return "gif";
        }
        if (o.length >= 12 && o[0] == 'R' && o[1] == 'I' && o[2] == 'F' && o[3] == 'F'
            && o[8] == 'W' && o[9] == 'E' && o[10] == 'B' && o[11] == 'P') {
            return "webp";
        }
        return null;
    }

    public void deleteImage(String relativePath) {
        // Rien à supprimer pour une image externe ; et "https://..." n'est pas un chemin valide sous Windows
        if (relativePath == null || relativePath.isBlank()
            || relativePath.startsWith("http://") || relativePath.startsWith("https://")) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(uploadsDir.getParent().toString(), relativePath));
        } catch (IOException ignored) {
            // suppression best-effort
        }
    }
}
