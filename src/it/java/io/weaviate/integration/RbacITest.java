package io.weaviate.integration;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import io.weaviate.ConcurrentTest;
import io.weaviate.client6.v1.api.Authentication;
import io.weaviate.client6.v1.api.WeaviateClient;
import io.weaviate.client6.v1.api.rbac.AliasesPermission;
import io.weaviate.client6.v1.api.rbac.BackupsPermission;
import io.weaviate.client6.v1.api.rbac.ClusterPermission;
import io.weaviate.client6.v1.api.rbac.CollectionsPermission;
import io.weaviate.client6.v1.api.rbac.DataPermission;
import io.weaviate.client6.v1.api.rbac.GroupsPermission;
import io.weaviate.client6.v1.api.rbac.McpPermission;
import io.weaviate.client6.v1.api.rbac.NamespacesPermission;
import io.weaviate.client6.v1.api.rbac.NodesPermission;
import io.weaviate.client6.v1.api.rbac.Permission;
import io.weaviate.client6.v1.api.rbac.ReplicatePermission;
import io.weaviate.client6.v1.api.rbac.Role;
import io.weaviate.client6.v1.api.rbac.RolesPermission;
import io.weaviate.client6.v1.api.rbac.RolesPermission.Scope;
import io.weaviate.client6.v1.api.rbac.TenantsPermission;
import io.weaviate.client6.v1.api.rbac.UsersPermission;
import io.weaviate.client6.v1.api.rbac.groups.GroupType;
import io.weaviate.client6.v1.api.rbac.roles.UserAssignment;
import io.weaviate.client6.v1.api.rbac.users.DbUser;
import io.weaviate.client6.v1.api.rbac.users.User;
import io.weaviate.client6.v1.api.rbac.users.UserType;
import io.weaviate.containers.Container;
import io.weaviate.containers.Container.ContainerGroup;
import io.weaviate.containers.MockOidc;
import io.weaviate.containers.Weaviate;
import io.weaviate.containers.Weaviate.Version;

public class RbacITest extends ConcurrentTest {
  private static final String ADMIN_USER = "admin-alex";
  private static final String API_KEY = "admin-alex-secret";

  /** Name of the root role, which exists by default. */
  private static final String ROOT_ROLE = "root";

  /** Name of the admin role, which exists by default. */
  private static final String ADMIN_ROLE = "admin";

  /** Name of the viewer role, which exists by default. */
  private static final String VIEWER_ROLE = "viewer";

  /** Optional license key. */
  private static final String LICENSE_KEY = System.getenv("WEAVIATE_LICENSE_KEY");

  private static final ContainerGroup container = Container.compose(
      Weaviate.custom()
          .withAdminUsers(ADMIN_USER)
          .withApiKeys(API_KEY)
          .withRbac()
          .withLicenseKey(LICENSE_KEY)
          .withMockOidc() // Enable OIDC to have Weaviate return different user types (db, db_env, oidc)
          .build(),
      MockOidc.issuer());

  private static final WeaviateClient client = container.getWeaviate()
      .getClient(fn -> fn.authentication(Authentication.apiKey(API_KEY)));

  @BeforeClass
  public static void __() {
    MockOidc.ensureStarted();
  }

  @Test
  public void test_roles_Lifecycle() throws IOException {
    // Arrange
    var myCollection = "Things";
    var nsRole = ns("VectorOwner");

    List<Permission> permissions = new ArrayList<>() {
      {
        add(Permission.backups(myCollection, BackupsPermission.Action.MANAGE));
        add(Permission.cluster(ClusterPermission.Action.READ));
        add(Permission.nodes(myCollection, NodesPermission.Action.READ));
        add(Permission.roles(VIEWER_ROLE, Scope.MATCH, RolesPermission.Action.CREATE));
        add(Permission.collections(myCollection, CollectionsPermission.Action.CREATE));
        add(Permission.data(myCollection, DataPermission.Action.UPDATE));
        add(Permission.tenants(myCollection, "my-tenant", TenantsPermission.Action.DELETE));
        add(Permission.users("my-user", UsersPermission.Action.READ));
        add(Permission.replicate(myCollection, "my-shard", ReplicatePermission.Action.READ));
      }
    };

    requireAtLeast(Weaviate.Version.V139, () -> {
      permissions.add(
          Permission.backups("OtherThings", BackupsPermission.Action.READ));
    });
    
    requireAtLeast(Weaviate.Version.V132, () -> {
      permissions.add(
          Permission.aliases("ThingsAlias", myCollection, AliasesPermission.Action.CREATE));
    });
    requireAtLeast(Weaviate.Version.V133, () -> {
      permissions.add(
          Permission.groups("my-group", GroupType.OIDC, GroupsPermission.Action.READ));
    });
    requireAtLeast(Weaviate.Version.V137, () -> {
      permissions.add(Permission.mcp(
          McpPermission.Action.CREATE,
          McpPermission.Action.READ,
          McpPermission.Action.UPDATE));
    });
    requireAtLeast(Weaviate.Version.V138, () -> {
      permissions.add(
          Permission.namespace("*", NamespacesPermission.Action.MANAGE));
    });

    // Act: create role
    client.roles.create(nsRole, permissions);

    var role = client.roles.get(nsRole);
    Assertions.assertThat(role).get()
        .as("created role")
        .returns(nsRole, Role::name)
        .extracting(Role::permissions, InstanceOfAssertFactories.list(Permission.class))
        .containsAll(permissions);

    // Act:: add extra permissions
    var extra = new Permission[] {
        Permission.data("Songs", DataPermission.Action.DELETE),
        Permission.users("john-doe", UsersPermission.Action.ASSIGN_AND_REVOKE),
    };
    client.roles.addPermissions(nsRole, extra);

    Assertions.assertThat(client.roles.hasPermission(nsRole, extra[0]))
        .as("has extra data permission")
        .isTrue();

    Assertions.assertThat(client.roles.hasPermission(nsRole, extra[1]))
        .as("has extra users permission")
        .isTrue();

    // Act: remove extra permissions
    client.roles.removePermissions(nsRole, extra);

    Assertions.assertThat(client.roles.hasPermission(nsRole, extra[0]))
        .as("extra data permission removed")
        .isFalse();

    Assertions.assertThat(client.roles.hasPermission(nsRole, extra[1]))
        .as("extra users permission removed")
        .isFalse();

    // Act: delete role
    client.roles.delete(nsRole);
    Assertions.assertThat(client.roles.exists(nsRole))
        .as("role is deleted")
        .isFalse();
  }

  @Test
  public void test_roles_list() throws IOException {
    Assertions.assertThat(client.roles.list())
        .extracting(Role::name)
        .contains(ROOT_ROLE, ADMIN_ROLE, VIEWER_ROLE);
  }

  @Test
  public void test_roles_assignedUsers() throws IOException {
    Assertions.assertThat(client.roles.assignedUserIds(ROOT_ROLE))
        .hasSize(1)
        .containsOnly(ADMIN_USER);
  }

  @Test
  public void test_roles_userAssignments() throws IOException {
    var assignments = client.roles.userAssignments(ROOT_ROLE);
    Assertions.assertThat(assignments)
        .hasSize(2)
        .extracting(UserAssignment::userId)
        .containsOnly(ADMIN_USER);

    Assertions.assertThat(assignments)
        .extracting(UserAssignment::userType)
        .containsOnly(UserType.DB_ENV_USER, UserType.OIDC);
  }

  @Test
  public void test_groups() throws IOException {
    Weaviate.Version.V133.orSkip();

    var mediaGroup = "./media-group";
    var friendGroup = "./friend-group";

    client.groups.assignRoles(mediaGroup, VIEWER_ROLE);
    client.groups.assignRoles(friendGroup, ADMIN_ROLE, VIEWER_ROLE);

    Assertions.assertThat(client.groups.assignedRoles(friendGroup))
        .as("assigned to " + friendGroup)
        .extracting(Role::name)
        .containsOnly(ADMIN_ROLE, VIEWER_ROLE);

    Assertions.assertThat(client.groups.knownGroupNames())
        .as("known group names")
        .contains(mediaGroup, friendGroup);

    client.groups.revokeRoles(mediaGroup, VIEWER_ROLE);
    Assertions.assertThat(client.groups.knownGroupNames())
        .as("know group names (no root)")
        .doesNotContain(mediaGroup);
  }

  @Test
  public void test_users_myUser() throws IOException {
    var adminRoles = Assertions.assertThat(client.users.myUser())
        .returns(ADMIN_USER, User::id)
        .extracting(User::roles, InstanceOfAssertFactories.list(Role.class))
        .extracting(Role::name)
        .actual();

    Assertions.assertThat(client.users.db.assignedRoles(ADMIN_USER))
        .extracting(Role::name)
        .containsAll(adminRoles);
  }

  @Test
  public void test_users_db() throws IOException {
    var userId = ns("user");
    var roleName = ns("rock-n-role");

    var apiKey = client.users.db.create(userId);
    assertValidApiKey(apiKey);

    client.roles.create(roleName);

    client.users.db.assignRoles(userId, roleName);
    Assertions.assertThat(client.users.db.assignedRoles(userId))
        .as("role assigned")
        .extracting(Role::name)
        .contains(roleName);

    client.users.db.revokeRoles(userId, roleName);
    Assertions.assertThat(client.users.db.assignedRoles(userId))
        .as("role revoked")
        .extracting(Role::name)
        .doesNotContain(roleName);

    var deactivated = client.users.db.deactivate(userId);
    Assertions.assertThat(deactivated)
        .as("user was deactivated")
        .isTrue();
    Assertions.assertThat(client.users.db.byName(userId)).get()
        .as("user is deactivated")
        .returns(false, DbUser::active);

    deactivated = client.users.db.deactivate(userId);
    Assertions.assertThat(deactivated)
        .as("user was already deactivated")
        .isFalse();

    var activated = client.users.db.activate(userId);
    Assertions.assertThat(activated)
        .as("user was activated")
        .isTrue();
    Assertions.assertThat(client.users.db.byName(userId)).get()
        .as("user is activated")
        .returns(true, DbUser::active);

    activated = client.users.db.activate(userId);
    Assertions.assertThat(activated)
        .as("user was already active")
        .isFalse();

    apiKey = client.users.db.rotateKey(userId);
    assertValidApiKey(apiKey);

    var all = client.users.db.list(users -> users.includeLastUsedAt(true));
    Assertions.assertThat(all)
        .as("list users include lastUsedTime ")
        .allMatch(user -> user.lastUsedAt() != null)
        .extracting(DbUser::id)
        .contains(userId, ADMIN_USER);

    var deleted = client.users.db.delete(userId);
    Assertions.assertThat(deleted)
        .as("user was deleted")
        .isTrue();
    Assertions.assertThat(client.users.db.byName(userId))
        .as("user is deleted")
        .isEmpty();

    deleted = client.users.db.delete(userId);
    Assertions.assertThat(deleted)
        .as("user was already deleted")
        .isFalse();
  }

  @Test
  public void test_users_oidc() throws IOException {
    var userId = ns("user");
    var roleName = ns("rock-n-role");

    client.roles.create(roleName);

    client.users.oidc.assignRoles(userId, roleName);
    Assertions.assertThat(client.users.oidc.assignedRoles(userId))
        .as("role assigned")
        .extracting(Role::name)
        .contains(roleName);

    client.users.oidc.revokeRoles(userId, roleName);
    Assertions.assertThat(client.users.oidc.assignedRoles(userId))
        .as("role revoked")
        .extracting(Role::name)
        .doesNotContain(roleName);
  }

  @Test
  public void test_userExpiration() throws IOException {
    requireAtLeast(Version.V141);
    Assume.assumeTrue("license key provided", LICENSE_KEY != null && !LICENSE_KEY.isBlank());

    OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    client.users.db.create("mayfly", u -> u.expiration(now.plusDays(1)));

    DbUser mayfly = client.users.db.byName("mayfly").orElseThrow();
    Assertions.assertThat(mayfly)
        .as("original expiry")
        .extracting(DbUser::userExpiresAt)
        .extracting(expiry -> expiry.minusDays(1).truncatedTo(ChronoUnit.SECONDS))
        .isEqualTo(now);

    client.users.db.updateUserExpiration("mayfly", now.plusDays(2));
    mayfly = client.users.db.byName("mayfly").orElseThrow();
    Assertions.assertThat(mayfly)
        .as("updated expiry")
        .extracting(DbUser::userExpiresAt)
        .extracting(expiry -> expiry.minusDays(2).truncatedTo(ChronoUnit.SECONDS))
        .isEqualTo(now);

    client.users.db.updateUserExpiration("mayfly", null);
    mayfly = client.users.db.byName("mayfly").orElseThrow();
    Assertions.assertThat(mayfly)
        .as("no expiry")
        .extracting(DbUser::userExpiresAt)
        .isNull();
  }

  /**
   * Create a new client with API-key authentication
   * and check that it can make authenticated requests.
   */
  private void assertValidApiKey(String apiKey) {
    Weaviate w = container.getWeaviate();
    try (final var c = w.getClient(cfg -> cfg.authentication(Authentication.apiKey(apiKey)))) {
      Assertions.assertThatCode(() -> c.isLive()).as("check API key is valid").doesNotThrowAnyException();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
