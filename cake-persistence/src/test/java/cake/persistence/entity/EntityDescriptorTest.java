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
        EntityDescriptor leftSide = new EntityDescriptor(Customer.class);
        EntityDescriptor rightSide = new EntityDescriptor(Customer.class);

        assertEquals(leftSide, rightSide, "EntityDescriptors for the same class should be equal.");
        assertEquals(leftSide.hashCode(), rightSide.hashCode());
    }

    @Test
    void notEqualEntityDescriptors() {
        EntityDescriptor leftSide = new EntityDescriptor(Customer.class);
        EntityDescriptor rightSide = new EntityDescriptor(Address.class);

        assertNotEquals(leftSide, rightSide, "EntityDescriptors for different classes should not be equal.");
    }

    @Test
    void nullTypeThrowsNullPointerException() {
        assertThrows(NullPointerException.class, () -> new EntityDescriptor(null));
    }

    @Test
    void extractsSnakeCaseLogicalNameAndKeyProperties() {
        EntityDescriptor customer = new EntityDescriptor(Customer.class);
        assertEquals(Customer.class, customer.type());
        assertEquals("customer", customer.logicalName());
        assertEquals(List.of("customerId"), customer.keyProperties());

        EntityDescriptor orderItem = new EntityDescriptor(OrderItem.class);
        assertEquals("order_item", orderItem.logicalName());
        assertEquals(List.of("orderId", "orderItemId"), orderItem.keyProperties());

        EntityDescriptor address = new EntityDescriptor(Address.class);
        assertEquals("address", address.logicalName());
        assertTrue(address.keyProperties().isEmpty());
    }

    @Test
    void extractsReadWritePropertyDescriptors() {
        EntityDescriptor customer = new EntityDescriptor(Customer.class);

        assertEquals(
                List.of(
                        new PropertyDescriptor("customerId", "customer_id", Long.class),
                        new PropertyDescriptor("customerTaxeDocument", "customer_taxe_document", String.class),
                        new PropertyDescriptor("name", "name", String.class)
                ),
                customer.properties()
        );
    }

    @Test
    void ignoresInvalidSettersAndNonReadWriteProperties() {
        EntityDescriptor descriptor = new EntityDescriptor(EdgeCaseEntity.class);

        assertEquals("edge_case_entity", descriptor.logicalName());
        assertTrue(descriptor.keyProperties().isEmpty());
        assertEquals(
                List.of(new PropertyDescriptor("active", "active", boolean.class)),
                descriptor.properties()
        );
    }
}

class OrderItem {
    private Long orderId;
    private Long orderItemId;
    private int quantity;

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public Long getOrderItemId() {
        return orderItemId;
    }

    public void setOrderItemId(Long orderItemId) {
        this.orderItemId = orderItemId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}

class EdgeCaseEntity {
    private boolean active;

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getReadOnly() {
        return "read-only";
    }

    public void setWriteOnly(String value) {
    }

    public void setWriteOnlyId(Long id) {
    }

    public void set() {
    }

    public void setFlag() {
    }

    public void setPair(String first, String second) {
    }
}

class Address {
    private String thoroughfareType;
    private String thoroughfare;
    private String streetNumber;
    private String postalCode;
    private String neighborhoodName;
    private String city;
    private String stateProvince;
    private String country;

    public String getThoroughfareType() {
        return thoroughfareType;
    }
    public void setThoroughfareType(String thoroughfareType) {
        this.thoroughfareType = thoroughfareType;
    }

    public String getThoroughfare() {
        return thoroughfare;
    }
    public void setThoroughfare(String thoroughfare) {
        this.thoroughfare = thoroughfare;
    }

    public String getStreetNumber() {
        return streetNumber;
    }
    public void setStreetNumber(String streetNumber) {
        this.streetNumber = streetNumber;
    }

    public String getPostalCode() {
        return postalCode;
    }
    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public String getNeighborhoodName() {
        return neighborhoodName;
    }
    public void setNeighborhoodName(String neighborhoodName) {
        this.neighborhoodName = neighborhoodName;
    }

    public String getCity() {
        return city;
    }
    public void setCity(String city) {
        this.city = city;
    }

    public String getStateProvince() {
        return stateProvince;
    }
    public void setStateProvince(String stateProvince) {
        this.stateProvince = stateProvince;
    }

    public String getCountry() {
        return country;
    }
    public void setCountry(String country) {
        this.country = country;
    }

}

class Customer {
    private java.lang.Long customerId;
    private java.lang.String customerTaxeDocument;
    private java.lang.String name;

    public java.lang.Long getCustomerId() {
        return customerId;
    }
    public void setCustomerId(java.lang.Long customerId) {
        this.customerId = customerId;
    }

    public java.lang.String getCustomerTaxeDocument() {
        return customerTaxeDocument;
    }
    public void setCustomerTaxeDocument(java.lang.String customerTaxeDocument) {
        this.customerTaxeDocument = customerTaxeDocument;
    }

    public java.lang.String getName() {
        return name;
    }
    public void setName(java.lang.String name) {
        this.name = name;
    }
}
