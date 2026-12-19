package pl.piomin.services.employee.controller;

import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.junit.QuarkusIntegrationTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import pl.piomin.services.employee.model.Employee;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusIntegrationTest
@TestHTTPEndpoint(EmployeeController.class)
public class EmployeeControllerIT {

    @Test
    void add() {
        Employee employee = new Employee(1L, 1L, "Josh Stevens", 23, "Developer");
        given().contentType(ContentType.JSON).body(employee)
                .when().post()
                .then().statusCode(200)
                .body("id", notNullValue());
    }

    @Test
    public void findAll() {
        given()
                .when().get()
                .then().statusCode(200)
                .body("size()", greaterThanOrEqualTo(3));
    }

    @Test
    public void findById() {
        given()
                .when().get("/1")
                .then().statusCode(200)
                .body("id", notNullValue());
    }
}
