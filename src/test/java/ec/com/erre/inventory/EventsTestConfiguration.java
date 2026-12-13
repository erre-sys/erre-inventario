package ec.com.erre.inventory;

import ec.com.erre.inventory.application.RecipeProductionHandler;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A real PostgreSQL and RabbitMQ, with the topology of erre-deploy for inventory (here declared by
 * the test: the service never declares it), and a probe queue that receives everything inventory
 * publishes.
 */
@TestConfiguration(proxyBeanMethods = false)
class EventsTestConfiguration {

    static final String QUEUE = "inventario";
    static final String DLQ = "inventario.dlq";
    static final String PROBE = "sonda";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18.1"));
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitContainer() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.1"));
    }

    @Bean
    Declarables topology() {
        var events = new TopicExchange("erre.eventos");
        var failed = new DirectExchange("erre.eventos.fallidos");
        var queue =
                QueueBuilder.durable(QUEUE)
                        .quorum()
                        .deadLetterExchange(failed.getName())
                        .deadLetterRoutingKey(QUEUE)
                        .build();
        var dlq = QueueBuilder.durable(DLQ).quorum().build();
        var probe = QueueBuilder.durable(PROBE).build();
        return new Declarables(
                events,
                failed,
                queue,
                dlq,
                probe,
                BindingBuilder.bind(queue).to(events).with(RecipeProductionHandler.TYPE),
                BindingBuilder.bind(dlq).to(failed).with(QUEUE),
                BindingBuilder.bind(probe).to(events).with("inventory.#"));
    }
}
