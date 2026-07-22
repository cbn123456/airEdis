package com.airedis.config;

import com.airedis.service.AircraftService;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.config.EnableIntegration;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.core.MessageProducer;
import org.springframework.integration.mqtt.core.DefaultMqttPahoClientFactory;
import org.springframework.integration.mqtt.core.MqttPahoClientFactory;
import org.springframework.integration.mqtt.inbound.MqttPahoMessageDrivenChannelAdapter;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Configuration
@EnableIntegration
public class MqttConfig {

    @Value("${mqtt.host}")
    private String host;

    @Value("${mqtt.clientId}")
    private String clientId;

    @Value("${mqtt.username}")
    private String username;

    @Value("${mqtt.password}")
    private String password;

    @Value("${mqtt.sensorTopic}")
    private String sensorTopic;

    @Value("${mqtt.alertTopic}")
    private String alertTopic;

    @Value("${mqtt.cmdTopic}")
    private String cmdTopic;

    @Autowired
    private AircraftService aircraftService;

    /** Outbound MQTT client for sending commands (lazy-init with auto-reconnect) */
    private MqttClient publisher;

    /** Generation counter to prevent stale SERVO_CLOSE commands */
    private final AtomicInteger servoGeneration = new AtomicInteger(0);

    // ======================== Inbound (Subscriber) ========================

    @Bean
    public MqttPahoClientFactory mqttClientFactory() {
        DefaultMqttPahoClientFactory factory = new DefaultMqttPahoClientFactory();
        MqttConnectOptions options = new MqttConnectOptions();
        options.setServerURIs(new String[] { host });
        options.setUserName(username);
        options.setPassword(password.toCharArray());
        options.setCleanSession(true);
        options.setConnectionTimeout(10);
        options.setAutomaticReconnect(true);
        factory.setConnectionOptions(options);
        return factory;
    }

    @Bean
    public MessageChannel mqttInputChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageProducer inbound() {
        MqttPahoMessageDrivenChannelAdapter adapter =
                new MqttPahoMessageDrivenChannelAdapter(
                        clientId + "-inbound",
                        mqttClientFactory(),
                        sensorTopic,
                        alertTopic);
        adapter.setCompletionTimeout(5000);
        adapter.setQos(1);
        adapter.setOutputChannel(mqttInputChannel());
        return adapter;
    }

    @Bean
    @ServiceActivator(inputChannel = "mqttInputChannel")
    public MessageHandler inboundHandler() {
        return message -> {
            String topic = (String) message.getHeaders().get(MqttHeaders.RECEIVED_TOPIC);
            String payload = (String) message.getPayload();

            if (topic == null) {
                log.warn("Received MQTT message with null topic");
                return;
            }

            if (topic.contains("sensors")) {
                log.debug("Sensor data received on topic [{}]: {}", topic, payload);
                // 从JSON中提取deviceId (ESP32=1, W601=2), 默认1
                int deviceId = 1;
                try {
                    com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
                    var node = om.readTree(payload);
                    if (node.has("deviceId")) deviceId = node.get("deviceId").asInt();
                } catch (Exception ex) { /* use default */ }
                aircraftService.storeSensorData(deviceId, payload);
            } else if (topic.contains("alert")) {
                log.info("Alert received on topic [{}]: {}", topic, payload);
            } else {
                log.debug("Unhandled MQTT topic [{}]: {}", topic, payload);
            }
        };
    }

    // ======================== Outbound (Publisher) ========================

    /**
     * Send a command to the device via MQTT.
     * Auto-reconnects the publisher if it is null or disconnected.
     *
     * @param cmd    command name (e.g. SERVO_OPEN, SERVO_CLOSE, BUZZER_ON)
     * @param reason human-readable reason for the command
     */
    public void sendCommand(String cmd, String reason) {
        try {
            ensureConnected();

            // Build JSON manually
            StringBuilder sb = new StringBuilder();
            sb.append("{\"cmd\":\"").append(cmd).append("\",\"reason\":\"").append(reason)
              .append("\",\"deviceId\":1,\"ts\":").append(System.currentTimeMillis());
            if ("SERVO_CLOSE".equals(cmd)) {
                sb.append(",\"gen\":").append(servoGeneration.get());
            }
            sb.append("}");
            String json = sb.toString();
            MqttMessage mqttMessage = new MqttMessage(json.getBytes());
            mqttMessage.setQos(1);
            publisher.publish(cmdTopic, mqttMessage);

            log.info("Command sent [{}] reason=[{}] to topic [{}]", cmd, reason, cmdTopic);
        } catch (MqttException e) {
            log.error("MQTT error sending command [{}]: {}", cmd, e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error sending command [{}]: {}", cmd, e.getMessage(), e);
        }
    }

    /**
     * Ensure the outbound MQTT client is connected.
     * Re-creates the client if it is null or disconnected.
     */
    private synchronized void ensureConnected() throws MqttException {
        if (publisher == null || !publisher.isConnected()) {
            if (publisher != null) {
                try {
                    publisher.close();
                } catch (MqttException ignored) {
                    // best-effort close
                }
            }

            publisher = new MqttClient(host, clientId + "-outbound");
            MqttConnectOptions options = new MqttConnectOptions();
            options.setUserName(username);
            options.setPassword(password.toCharArray());
            options.setAutomaticReconnect(true);
            options.setCleanSession(true);
            options.setConnectionTimeout(10);
            publisher.connect(options);

            log.info("Outbound MQTT client connected to {} as {}", host, clientId + "-outbound");
        }
    }

    public int nextServoGeneration() { return servoGeneration.incrementAndGet(); }
    public int getServoGeneration() { return servoGeneration.get(); }

    @PreDestroy
    public void destroy() {
        if (publisher != null && publisher.isConnected()) {
            try {
                publisher.disconnect();
                publisher.close();
                log.info("Outbound MQTT client disconnected");
            } catch (MqttException e) {
                log.warn("Error closing outbound MQTT client: {}", e.getMessage());
            }
        }
    }
}
