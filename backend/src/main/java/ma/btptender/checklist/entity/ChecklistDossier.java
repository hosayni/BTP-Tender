package ma.btptender.checklist.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "checklists_dossier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChecklistDossier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entreprise_id", nullable = false)
    private Long entrepriseId;

    @Column(name = "appel_offre_id", nullable = false)
    private Long appelOffreId;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    @Column(name = "taux_avancement", nullable = false)
    private int tauxAvancement;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_dossier", nullable = false)
    private StatutDossier statutDossier;

    @OneToMany(mappedBy = "checklist", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ChecklistItem> items = new ArrayList<>();

    public void addItem(ChecklistItem item) {
        if (items == null) {
            items = new ArrayList<>();
        }
        items.add(item);
        item.setChecklist(this);
    }

    /**
     * Recalcule le taux d'avancement (0-100%) et le statut global du dossier
     * en fonction de l'état de ses pièces.
     */
    public void recalculerAvancement() {
        if (items == null || items.isEmpty()) {
            this.tauxAvancement = 100;
            this.statutDossier = StatutDossier.PRET;
            return;
        }

        long pretes = items.stream()
                .filter(item -> item.getStatut() == StatutItemChecklist.PRETE)
                .count();
        long disponibles = items.stream()
                .filter(item -> item.getStatut() == StatutItemChecklist.DISPONIBLE)
                .count();

        this.tauxAvancement = Math.round((pretes * 100f) / items.size());

        if (this.tauxAvancement == 100) {
            this.statutDossier = StatutDossier.PRET;
        } else if (pretes > 0 || disponibles > 0) {
            this.statutDossier = StatutDossier.EN_COURS;
        } else {
            this.statutDossier = StatutDossier.INCOMPLET;
        }
    }
}
