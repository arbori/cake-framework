package cake.persistence.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import cake.persistence.entity.EntityDescriptor.PropertyDescriptor;

class EntityDescriptorTest {

    @Test
    void equalEntityDescriptors() {
        EntityDescriptor leftSide = new EntityDescriptor(cake.userapp.dao.Customer.class);
        EntityDescriptor rightSide = new EntityDescriptor(cake.userapp.dao.Customer.class);

        assertEquals(leftSide, rightSide, "EntityDescriptors for the same class should be equal.");
        assertEquals(leftSide.hashCode(), rightSide.hashCode());
    }

    @Test
    void notEqualEntityDescriptors() {
        EntityDescriptor leftSide = new EntityDescriptor(cake.userapp.dao.Customer.class);
        EntityDescriptor rightSide = new EntityDescriptor(cake.userapp.dao.Address.class);

        assertNotEquals(leftSide, rightSide, "EntityDescriptors for different classes should not be equal.");
    }

    @Test
    void nullTypeThrowsNullPointerException() {
        assertThrows(NullPointerException.class, () -> new EntityDescriptor(null));
    }

    @Test
    void extractsSnakeCaseLogicalNameAndKeyProperties() {
        EntityDescriptor customer = new EntityDescriptor(cake.userapp.dao.Customer.class);
        assertEquals(cake.userapp.dao.Customer.class, customer.type());
        assertEquals("customer", customer.logicalName());
        assertEquals(List.of("customerId"), customer.keyProperties());

        EntityDescriptor orderItem = new EntityDescriptor(cake.userapp.dao.OrderItem.class);
        assertEquals("order_item", orderItem.logicalName());
        assertEquals(List.of("orderId", "orderItemId"), orderItem.keyProperties());

        EntityDescriptor address = new EntityDescriptor(cake.userapp.dao.Address.class);
        assertEquals("address", address.logicalName());
        assertTrue(address.keyProperties().isEmpty());
    }

    @Test
    void extractsReadWritePropertyDescriptors() {
        EntityDescriptor customer = new EntityDescriptor(cake.userapp.dao.Customer.class);

        assertEquals(
                List.of(
                        new PropertyDescriptor("customerId", "customer_id", Long.class),
                        new PropertyDescriptor("customerTaxeDocument", "customer_taxe_document", String.class),
                        new PropertyDescriptor("name", "name", String.class)),
                customer.properties());
    }

    @Test
    void ignoresInvalidSettersAndNonReadWriteProperties() {
        EntityDescriptor descriptor = new EntityDescriptor(cake.userapp.dao.EdgeCase.class);

        assertEquals("edge_case_entity", descriptor.logicalName());
        assertTrue(descriptor.keyProperties().isEmpty());
        assertEquals(
                List.of(new PropertyDescriptor("active", "active", boolean.class)),
                descriptor.properties());
    }
}
