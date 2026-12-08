package ma.btptender.appeloffre.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "appels_offres")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppelOffre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String objet;

    @Column(nullable = false)
    private String organisme;

    @Column(nullable = false)
    private String secteur;

    @Column(nullable = false)
    private String localisation;

    @Column(name = "date_limite", nullable = false)
    private LocalDateTime dateLimite;

    @OneToMany(mappedBy = "appelOffre", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<DocumentAO> documents = new ArrayList<>();

    public void addDocument(DocumentAO document) {
        if (documents == null) {
            documents = new ArrayList<>();
        }
        documents.add(document);
        document.setAppelOffre(this);
    }
}
