package io.weaviate.containers;

import java.time.Duration;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;

public class MockOidc extends GenericContainer<MockOidc> {
  public static final String CLIENT_ID = "mock-oidc-test";
  public static final String CLIENT_SECRET = "Secret";

  public static final String HOSTNAME = "127.0.0.1.nip.io";
  private static final int ISSUER_PORT = 48001;
  private static final int HELPER_HOST_PORT = 48003;
  public static final int HELPER_CONTAINER_PORT = 8080;
  public static final String ISSUER_OIDC_URL = "http://" + HOSTNAME + ":" + ISSUER_PORT + "/oidc";

  private MockOidc() {
    super(IMAGE);
  }

  @SuppressWarnings("resource")
  public static MockOidc createIssuer() {
    return new MockOidc()
        .withCommand("/bin/issuer")
        .withNetworkAliases(HOSTNAME)
        .withEnv("MOCK_HOSTNAME", HOSTNAME)
        .withLocalPortBinding(ISSUER_PORT, ISSUER_PORT)
        .waitingFor(Wait.forHttp("/oidc/.well-known/openid-configuration")
            .forPort(ISSUER_PORT)
            .forStatusCode(200)
            .withStartupTimeout(Duration.ofSeconds(60)));
  }

  @SuppressWarnings("resource")
  public static MockOidc createHelper(MockOidc issuer) {
    return new MockOidc()
        .withCommand("/bin/helper")
        .withNetworkAliases(HOSTNAME)
        .withEnv("MOCK_HOSTNAME", HOSTNAME + ":" + ISSUER_PORT)
        .withLocalPortBinding(HELPER_CONTAINER_PORT, HELPER_HOST_PORT)
        .dependsOn(issuer)
        .withNetwork(issuer.getNetwork());
  }

  private MockOidc withLocalPortBinding(int source, int destination) {
    return withExposedPorts(source)
        .withCreateContainerCmdModifier(cmd -> cmd.getHostConfig()
            .withPortBindings(
                new PortBinding(
                    Ports.Binding.bindIpAndPort("127.0.0.1", destination),
                    ExposedPort.tcp(source))));
  }

  // Test fixtures from weaviate/weaviate v1.41.0
  private static final String WEAVIATE_PATH = "https://raw.githubusercontent.com/weaviate/weaviate/4026ba9c88ff36c9b3595dc79b18f07a372314a7/test/docker";

  private static final ImageFromDockerfile IMAGE = new ImageFromDockerfile("mock-oidc", false)
      .withDockerfileFromBuilder(builder -> builder
          .from("golang:1.26-alpine")
          .workDir("/src")
          .run("go mod init test-issuer && go get github.com/weaviate/mockoidc@v0.0.2")
          .add(WEAVIATE_PATH + "/mockoidc/mockoidc.go", "./issuer.go")
          .run("go build -o /bin/issuer issuer.go")
          .add(WEAVIATE_PATH + "/mockoidchelper/mockoidc_helper.go", "./helper.go")
          .run("go build -o /bin/helper helper.go")
          .build());
}
