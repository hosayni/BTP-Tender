package ma.btptender.entreprise.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "documents_entreprise")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentEntreprise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "type_document", nullable = false)
    private String typeDocument;

    @Column(name = "fichier_url", nullable = false)
    private String fichierUrl;

    @Column(name = "date_expiration")
    private LocalDate dateExpiration;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutDocument statut;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    /**
     * Vérifie si le document est réellement expiré à la date de référence donnée.
     */
    public boolean estExpire(LocalDate dateRef) {
        if (dateRef == null || dateExpiration == null) {
            return false;
        }
        return dateExpiration.isBefore(dateRef);
    }

    /**
     * Renouvelle la référence du document et réinitialise son statut administratif à VALIDE.
     */
    public void renouveler(String nouvelleUrl, LocalDate nouvelleDateExpiration) {
        if (nouvelleUrl == null || nouvelleUrl.isBlank()) {
            throw new IllegalArgumentException("L'URL du document renouvelé est obligatoire.");
        }
        if (nouvelleDateExpiration == null) {
            throw new IllegalArgumentException("La nouvelle date d'expiration est obligatoire.");
        }
        this.fichierUrl = nouvelleUrl.trim();
        this.dateExpiration = nouvelleDateExpiration;
        this.statut = StatutDocument.VALIDE;
    }
}
