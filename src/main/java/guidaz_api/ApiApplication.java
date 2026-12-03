package guidaz_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class ApiApplication {

	public static void main(String[] args) {
		// As regras de "horário passado" e "24h de antecedência" usam o relógio do servidor.
		TimeZone.setDefault(TimeZone.getTimeZone("America/Recife"));
		SpringApplication.run(ApiApplication.class, args);
	}

}
