package guidaz_api.model.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Table(name = "tb_instrutores")
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Instrutor extends Usuario {

    private String categoriasLecionadas;

    private String veiculoModelo;
    private Integer veiculoAno;
    private String veiculoPlaca;

    private String cnh;
    private String credencial;

    @Column(name = "chave_pix", length = 140)
    private String chavePix;

    @Column(name = "valor_hora", precision = 10, scale = 2)
    private BigDecimal valorHora;

    @Column(length = 300)
    private String biografia;
}
