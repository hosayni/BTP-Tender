package ma.btptender.entreprise.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "entreprises")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Entreprise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "raison_sociale", nullable = false)
    private String raisonSociale;

    @Column(name = "secteur_activite", nullable = false)
    private String secteurActivite;

    @Column(nullable = false)
    private String localisation;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "entreprise_qualifications", joinColumns = @JoinColumn(name = "entreprise_id"))
    @Column(name = "qualification", nullable = false)
    @Builder.Default
    private List<String> qualifications = new ArrayList<>();

    @Column(name = "capacite_financiere", precision = 18, scale = 2)
    private BigDecimal capaciteFinanciere;

    @OneToMany(mappedBy = "entreprise", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DocumentEntreprise> documents = new ArrayList<>();

    @OneToMany(mappedBy = "entreprise")
    @Builder.Default
    private List<Utilisateur> utilisateurs = new ArrayList<>();

    public void addDocument(DocumentEntreprise document) {
        if (documents == null) {
            documents = new ArrayList<>();
        }
        documents.add(document);
        document.setEntreprise(this);
    }

    /**
     * Retourne les documents administrativement valides et non expirés à la date de référence.
     */
    public List<DocumentEntreprise> getDocumentsValides(LocalDate dateRef) {
        if (documents == null || dateRef == null) {
            return List.of();
        }
        return documents.stream()
                .filter(doc -> doc.getStatut() == StatutDocument.VALIDE && !doc.estExpire(dateRef))
                .toList();
    }

    public List<DocumentEntreprise> getDocumentsValides() {
        return getDocumentsValides(LocalDate.now());
    }
}
