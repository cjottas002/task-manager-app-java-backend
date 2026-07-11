package org.taskmanager.jlortega.task.infrastructure.demo;

import org.taskmanager.jlortega.task.application.TaskService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;

import java.util.UUID;

@Profile("demo")
@Configuration(proxyBeanMethods = false)
public class DemoDataConfiguration {

	private static final UUID DEMO_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

	@Bean
	ApplicationRunner loadDemoTasks(TaskService taskService) {
		return new DemoTaskInitializer(taskService);
	}

	private record DemoTaskInitializer(TaskService taskService) implements ApplicationRunner, Ordered {

		@Override
		public int getOrder() {
			return Ordered.HIGHEST_PRECEDENCE + 1;
		}

		@Override
		public void run(ApplicationArguments arguments) {
			if (!taskService.findAll(DEMO_USER_ID).isEmpty()) {
				return;
			}

			taskService.create(
					DEMO_USER_ID,
					"Diseñar el formulario de nueva tarea",
					"El siguiente incremento añadirá escritura y validación.");
			taskService.create(
					DEMO_USER_ID,
					"Añadir validaciones de entrada",
					"Título obligatorio, longitudes máximas y mensajes claros.");
			taskService.create(
					DEMO_USER_ID,
					"Crear pruebas de navegación",
					"Cubrir el flujo completo desde el navegador hasta PostgreSQL.");
		}
	}
}
