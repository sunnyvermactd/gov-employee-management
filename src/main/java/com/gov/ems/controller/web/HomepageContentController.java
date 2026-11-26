package com.gov.ems.controller.web;

import com.gov.ems.entity.HomepageResource;
import com.gov.ems.repository.HomepageResourceRepository;
import com.gov.ems.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.*;
import java.util.*;

@Controller @RequiredArgsConstructor
public class HomepageContentController {
    private final HomepageResourceRepository repository;
    private static final Set<String> CATEGORIES = Set.of("NOTICE", "EMPLOYEE", "DEPARTMENT", "DOWNLOAD", "QUICK_LINK");
    @Value("${ems.storage.homepage-documents:uploads/homepage-documents}") private String storageDirectory;
    @Value("${ems.storage.homepage-logos:uploads/homepage-logos}") private String logoDirectory;

    @GetMapping("/admin/homepage") @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String manage(@AuthenticationPrincipal UserPrincipal user, Model model) {
        model.addAttribute("user", user);
        model.addAttribute("activeMenu", "homepage");
        model.addAttribute("resources", repository.findAllByOrderByDisplayOrderAscIdDesc());
        model.addAttribute("categories", CATEGORIES);
        return "admin/homepage-content";
    }

    @PostMapping("/admin/homepage/save") @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String save(@RequestParam(required=false) Long id, @RequestParam String category,
                       @RequestParam String title, @RequestParam(required=false) String description,
                       @RequestParam(required=false) String url, @RequestParam(defaultValue="0") Integer displayOrder,
                       @RequestParam(defaultValue="false") boolean active,
                       @RequestParam(required=false) MultipartFile document,
                       @RequestParam(required=false) MultipartFile logo,
                       @RequestParam(defaultValue="false") boolean removeLogo,
                       @RequestParam(defaultValue="false") boolean removeDocument,
                       RedirectAttributes redirect) {
        try {
            if (!CATEGORIES.contains(category)) throw new IllegalArgumentException("Invalid category");
            title = title == null ? "" : title.trim();
            if (title.isBlank() || title.length() > 180) throw new IllegalArgumentException("Title must contain 1–180 characters");
            if (description != null && description.length() > 600) throw new IllegalArgumentException("Description too long");
            if (url != null && !url.isBlank()) {
                if (url.length() > 1500) throw new IllegalArgumentException("URL too long");
                URI uri = URI.create(url.trim());
                if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null)
                    throw new IllegalArgumentException("Only valid http/https URLs are allowed");
            }
            HomepageResource resource = id == null ? new HomepageResource() : repository.findById(id).orElseThrow();
            resource.setCategory(category);
            resource.setTitle(title);
            resource.setDescription(description == null ? null : description.trim());
            resource.setUrl(url == null || url.isBlank() ? null : url.trim());
            resource.setDisplayOrder(Math.max(0, displayOrder == null ? 0 : displayOrder));
            resource.setActive(active);
            if (removeDocument) { resource.setDocumentPath(null); resource.setDocumentName(null); }
            if (removeLogo) { resource.setLogoPath(null); resource.setLogoName(null); }
            if (logo != null && !logo.isEmpty()) {
                if (logo.getSize() > 2L * 1024 * 1024) throw new IllegalArgumentException("Logo must be 2 MB or less");
                String logoOriginal = Optional.ofNullable(logo.getOriginalFilename()).orElse("logo");
                byte[] head;
                try (InputStream in = logo.getInputStream()) { head = in.readNBytes(12); }
                boolean png = head.length >= 8 && (head[0] & 255) == 137 && head[1] == 80 && head[2] == 78 && head[3] == 71 && head[4] == 13 && head[5] == 10 && head[6] == 26 && head[7] == 10;
                boolean jpg = head.length >= 3 && (head[0] & 255) == 255 && (head[1] & 255) == 216 && (head[2] & 255) == 255;
                boolean webp = head.length >= 12 && new String(head,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(head,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
                if (!(png || jpg || webp)) throw new IllegalArgumentException("Logo must be a PNG, JPEG, or WebP image");
                Path dir = Paths.get(logoDirectory).toAbsolutePath().normalize();
                Files.createDirectories(dir);
                String filename = UUID.randomUUID() + (png ? ".png" : jpg ? ".jpg" : ".webp");
                Files.copy(logo.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
                resource.setLogoPath(filename);
                resource.setLogoName(logoOriginal.replaceAll("[\\/\r\n]", "_").substring(0, Math.min(200,logoOriginal.length())));
            }
            if (document != null && !document.isEmpty()) {
                if (document.getSize() > 5L * 1024 * 1024) throw new IllegalArgumentException("Maximum document size is 5 MB");
                String original = Optional.ofNullable(document.getOriginalFilename()).orElse("document.pdf");
                String extension = original.toLowerCase(Locale.ROOT).endsWith(".pdf") ? ".pdf" : "";
                if (extension.isEmpty()) throw new IllegalArgumentException("Only PDF documents are allowed");
                try (InputStream in = document.getInputStream()) {
                    byte[] signature = in.readNBytes(5);
                    if (!Arrays.equals(signature, "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                        throw new IllegalArgumentException("Invalid PDF file");
                }
                Path directory = Paths.get(storageDirectory).toAbsolutePath().normalize();
                Files.createDirectories(directory);
                String name = UUID.randomUUID() + extension;
                Path target = directory.resolve(name);
                Files.copy(document.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
                resource.setDocumentPath(name);
                resource.setDocumentName(original.replaceAll("[\\/\r\n]", "_").substring(0, Math.min(200, original.length())));
            }
            if (resource.getUrl() == null && resource.getDocumentPath() == null) throw new IllegalArgumentException("Enter a URL or upload a PDF");
            repository.save(resource);
            redirect.addFlashAttribute("successMessage", "Homepage resource saved successfully");
        } catch (Exception ex) { redirect.addFlashAttribute("errorMessage", ex.getMessage()); }
        return "redirect:/admin/homepage";
    }

    @PostMapping("/admin/homepage/{id}/delete") @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        repository.deleteById(id);
        redirect.addFlashAttribute("successMessage", "Resource deleted");
        return "redirect:/admin/homepage";
    }

    @GetMapping("/public/homepage-logos/{id}")
    public ResponseEntity<Resource> logo(@PathVariable Long id) throws Exception {
        HomepageResource item = repository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (!item.isActive() || item.getLogoPath() == null)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        Path directory = Paths.get(logoDirectory).toAbsolutePath().normalize();
        Path path = directory.resolve(item.getLogoPath()).normalize();
        if (!path.startsWith(directory) || !Files.isRegularFile(path))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        String name = item.getLogoPath().toLowerCase(Locale.ROOT);
        MediaType type = name.endsWith(".png") ? MediaType.IMAGE_PNG : name.endsWith(".webp") ? MediaType.parseMediaType("image/webp") : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600").body(new UrlResource(path.toUri()));
    }

    @GetMapping("/public/homepage-documents/{id}")
    public ResponseEntity<Resource> document(@PathVariable Long id) throws Exception {
        HomepageResource item = repository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (!item.isActive() || item.getDocumentPath() == null)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        Path directory = Paths.get(storageDirectory).toAbsolutePath().normalize();
        Path file = directory.resolve(item.getDocumentPath()).normalize();
        if (!file.startsWith(directory) || !Files.isRegularFile(file))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"homepage-document.pdf\"")
            .header("X-Content-Type-Options", "nosniff")
            .body(new UrlResource(file.toUri()));
    }
}
