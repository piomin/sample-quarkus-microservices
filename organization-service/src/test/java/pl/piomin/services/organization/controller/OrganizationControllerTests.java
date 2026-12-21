package pl.piomin.services.organization.controller;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.ws.rs.InternalServerErrorException;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.mockito.Mockito;
import pl.piomin.services.organization.client.DepartmentClient;
import pl.piomin.services.organization.client.EmployeeClient;
import pl.piomin.services.organization.model.Employee;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import pl.piomin.services.organization.model.Department;
import pl.piomin.services.organization.model.Organization;
import pl.piomin.services.organization.repository.OrganizationRepository;

import jakarta.inject.Inject;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
public class OrganizationControllerTests {

    @Inject
    OrganizationRepository repository;
    @InjectMock
    @RestClient
    DepartmentClient departmentClient;
    @InjectMock
    @RestClient
    EmployeeClient employeeClient;

    @Test
    public void testFindAll() {
        given().when().get("/organizations").then().statusCode(200).body(notNullValue());
    }

    @Test
    public void testFindById() {
        Organization organization = new Organization("Test3", "Address3");
        organization = repository.add(organization);
        given().when().get("/organizations/{id}", organization.getId()).then().statusCode(200)
                .body("id", equalTo(organization.getId().intValue()))
                .body("name", equalTo(organization.getName()));
    }

    @Test
    public void testFindByIdWithDepartments() {
        Mockito.when(departmentClient.findByOrganization(1L))
                .thenReturn(List.of(new Department(1L, "Test1", Collections.emptyList())));
        given().when().get("/organizations/{id}/with-departments", 1L).then().statusCode(200)
                .body(notNullValue())
                .body("departments.size()", is(1));
    }

    @Test
    public void testFindByIdWithDepartmentsAndEmployees() {
        Mockito.when(departmentClient.findByOrganizationWithEmployees(1L)).thenReturn(Collections.emptyList());
        given().when().get("/organizations/{id}/with-departments-and-employees", 1L).then().statusCode(200)
                .body(notNullValue())
                .body("departments.size()", is(0));
    }

    @Test
    public void testFindByIdWithEmployees() {
        Mockito.when(employeeClient.findByOrganization(1L))
                .thenReturn(List.of(new Employee(1L, "Test1", 30, "Developer")));
        given().when().get("/organizations/{id}/with-employees", 1L).then().statusCode(200)
                .body(notNullValue())
                .body("employees.size()", is(1));
    }

    @Test
    public void testAdd() {
        Organization organization = new Organization("Test5", "Address5");
        given().contentType("application/json").body(organization)
                .when().post("/organizations").then().statusCode(200)
                .body("id", notNullValue())
                .body("name", equalTo(organization.getName()));
    }

    @Test
    public void testAddIgnoresClientSuppliedDepartments() {
        Organization organization = new Organization("Test6", "Address6");
        organization.setDepartments(List.of(new Department(999L, "fabricated", Collections.emptyList())));

        Response response = given().contentType(ContentType.JSON).body(organization)
                .when().post("/organizations");

        response.then().statusCode(200)
                .body("id", notNullValue())
                .body("name", equalTo(organization.getName()))
                .body("departments.size()", is(0));

        Long id = response.jsonPath().getLong("id");
        Organization stored = repository.findById(id);
        assertEquals(0, stored.getDepartments().size(), "Server-populated departments must not be settable by clients");
    }

    @Test
    public void testFindByIdNotFound() {
        given().when().get("/organizations/{id}", 999999L).then().statusCode(404);
    }

    @Test
    public void testInvalidAdd() {
        Organization organization = new Organization();
        given().contentType("application/json").body(organization).when().post("/organizations").then().statusCode(400);
    }

    @Test
    public void testFindByIdWithDepartmentsOverriddenResponse() {
        Mockito.when(departmentClient.findByOrganization(1L)).thenReturn(List.of(
                new Department(1L, "Dept A", Collections.emptyList()),
                new Department(2L, "Dept B", Collections.emptyList()),
                new Department(3L, "Dept C", Collections.emptyList())));
        given().when().get("/organizations/{id}/with-departments", 1L).then().statusCode(200)
                .body("departments.size()", is(3))
                .body("departments[1].name", equalTo("Dept B"));
    }

    @Test
    public void testFindByIdWithDepartmentsAndEmployeesOverriddenResponse() {
        Mockito.when(departmentClient.findByOrganizationWithEmployees(1L)).thenReturn(List.of(
                new Department(1L, "Dept A", List.of(
                        new Employee(1L, "Emp 1", 30, "Developer"),
                        new Employee(2L, "Emp 2", 40, "Architect")))));
        given().when().get("/organizations/{id}/with-departments-and-employees", 1L).then().statusCode(200)
                .body("departments.size()", is(1))
                .body("departments[0].employees.size()", is(2))
                .body("departments[0].employees[1].name", equalTo("Emp 2"));
    }

    @Test
    public void testFindByIdWithEmployeesOverriddenResponse() {
        Mockito.when(employeeClient.findByOrganization(1L)).thenReturn(List.of(
                new Employee(1L, "Emp 1", 30, "Developer"),
                new Employee(2L, "Emp 2", 40, "Architect")));
        given().when().get("/organizations/{id}/with-employees", 1L).then().statusCode(200)
                .body("employees.size()", is(2))
                .body("employees[0].name", equalTo("Emp 1"));
    }

    @Test
    public void testFindByIdWithEmployeesNotFound() {
        given().when().get("/organizations/{id}/with-employees", 999999L).then().statusCode(404);
        Mockito.verifyNoInteractions(employeeClient);
    }

    @Test
    public void testFindByIdWithDepartmentsDownstreamFailure() {
        Mockito.when(departmentClient.findByOrganization(1L)).thenThrow(new InternalServerErrorException());
        given().when().get("/organizations/{id}/with-departments", 1L).then().statusCode(500);
    }

    @Test
    public void testConcurrentAddProducesUniqueIds() throws InterruptedException {
        int threadCount = 10;
        List<Long> ids = new CopyOnWriteArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                Organization org = new Organization("Concurrent Org " + index, "Address " + index);
                Response response = given().contentType(ContentType.JSON).body(org)
                        .when().post("/organizations");
                long id = response.jsonPath().getLong("id");
                ids.add(id);
            });
        }
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        assertEquals(threadCount, ids.size(), "All requests should have completed");
        Set<Long> uniqueIds = ids.stream().collect(Collectors.toSet());
        assertEquals(threadCount, uniqueIds.size(), "All assigned IDs must be unique");
    }

}
