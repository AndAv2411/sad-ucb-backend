package bo.edu.ucb.saducb.modules.seguridad.repository;

import bo.edu.ucb.saducb.modules.seguridad.entity.TokenRevocado;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenRevocadoRepository extends JpaRepository<TokenRevocado, Long> {

	boolean existsByTokenJti(String tokenJti);
}
