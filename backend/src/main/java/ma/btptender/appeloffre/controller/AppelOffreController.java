package ma.btptender.appeloffre.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.appeloffre.dto.AppelOffreResponse;
import ma.btptender.appeloffre.dto.CreateAppelOffreRequest;
import ma.btptender.appeloffre.dto.CreateDocumentRequest;
import ma.btptender.appeloffre.service.AppelOffreService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/appels-offres")
@RequiredArgsConstructor
@Tag(name = "Appels d'Offres", description = "Collecte, recherche et gestion des appels d'offres BTP")
public class AppelOffreController {

    private final AppelOffreService appelOffreService;

    @GetMapping
    @Operation(summary = "Rechercher et filtrer les appels d'offres")
    public ResponseEntity<List<AppelOffreResponse>> search(
            @RequestParam(required = false) String secteur,
            @RequestParam(required = false) String localisation,
            @RequestParam(required = false) String motCle,
            @RequestParam(required = false) Boolean ouvertUniquement) {
        return ResponseEntity.ok(appelOffreService.search(secteur, localisation, motCle, ouvertUniquement));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer le détail d'un appel d'offres par identifiant")
    public ResponseEntity<AppelOffreResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(appelOffreService.getById(id));
    }

    @PostMapping
    @Operation(summary = "Importer/collecter un nouvel appel d'offres et publier l'événement RabbitMQ")
    public ResponseEntity<AppelOffreResponse> importAppelOffre(
            @Valid @RequestBody CreateAppelOffreRequest request) {
        AppelOffreResponse created = appelOffreService.importAppelOffre(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{id}/documents")
    @Operation(summary = "Ajouter un document à un appel d'offres et publier l'événement RabbitMQ")
    public ResponseEntity<AppelOffreResponse> addDocument(
            @PathVariable Long id,
            @Valid @RequestBody CreateDocumentRequest request) {
        AppelOffreResponse updated = appelOffreService.addDocument(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(updated);
    }
}
