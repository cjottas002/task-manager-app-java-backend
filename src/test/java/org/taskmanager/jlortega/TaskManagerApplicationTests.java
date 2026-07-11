package org.taskmanager.jlortega;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class TaskManagerApplicationTests {

	@Test
	void shouldLoadApiApplicationContext() {
		// La aserción es que el contexto completo de la API arranque sin errores.
	}
}
