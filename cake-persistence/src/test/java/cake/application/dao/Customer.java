package cake.application.dao;

public class Customer {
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
