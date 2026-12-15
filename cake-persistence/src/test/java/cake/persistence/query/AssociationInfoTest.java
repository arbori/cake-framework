package cake.persistence.query;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collection;

import org.junit.jupiter.api.Test;

import cake.persistence.exception.AssociationException;

public class AssociationInfoTest {
    class FakeQueryBuilder<E> extends QueryBuilder<E> {

        public FakeQueryBuilder(Class<E> entity) {
            super(entity);
        }

        @Override
        public Collection<E> retrieve() {
            throw new UnsupportedOperationException("Unimplemented method 'retrieve'");
        }
    }

    class Address {
        private Long addressId;

        public Long getAddressId() {
            return addressId;
        }
        public void setAddressId(Long addressId) {
            this.addressId = addressId;
        }
    }

    class OID {
        private Long customerId;
        private Long taxDocument;

        public Long getCustomerId() {
            return customerId;
        }
        public void setCustomerId(Long customerId) {
            this.customerId = customerId;
        }

        public Long getTaxDocument() {
            return taxDocument;
        }
        public void setTaxDocument(Long taxDocument) {
            this.taxDocument = taxDocument;
        }
    }

    class Customer {
        private OID oid = new OID();

        private Address primaryAddress;
        private Address secundaryAddress;

        public OID oid() {
            return oid;
        }

        public Long getCustomerId() {
            return oid.getCustomerId();
        }
        public void setCustomerId(Long customerId) {
            this.oid.setCustomerId(customerId);
        }

        public Long getTaxDocument() {
            return oid.getTaxDocument();
        }
        public void setTaxDocument(Long taxDocument) {
            this.oid.setTaxDocument(taxDocument);
        }

        public Address getPrimaryAddress() {
            return primaryAddress;
        }
        public void setPrimaryAddress(Address primaryAddress) {
            this.primaryAddress = primaryAddress;
        }

        public Address getsecundaryAddress() {
            return secundaryAddress;
        }
        public void setsecundaryAddress(Address secundaryAddress) {
            this.secundaryAddress = secundaryAddress;
        }
    }

    class BrokenCustomer {
        private final Address primaryAddress = null;

        public Address getPrimaryAddress() {
            return primaryAddress;
        }
    }

    @Test void associationInfoChooseProperty() throws AssociationException {
        // compile-time check disguised as a runtime one:
        // if AssociationInfo ever regains <E>, this line stops compiling
        AssociationInfo info = new AssociationInfo(Customer.class, Address.class, true);
        assertEquals("secundaryAddress", info.getFieldName());
    }

    @Test void hydrateViaFieldRejectsFinalFieldWithoutCtorOrSetter() throws AssociationException {
        // BrokenCustomer has: private final Address primaryAddress; (no ctor, no setter)
        var info = new AssociationInfo(BrokenCustomer.class, Address.class, false);
        assertFalse(info.hydrateViaSetter());
        assertFalse(info.hydrateViaConstructor());
        assertFalse(info.hydrateViaField());
    }

    @Test void duplicateAssociationIsRejected() throws AssociationException {
        var b = new FakeQueryBuilder<>(Customer.class);
        b.associateWith(Address.class);
        assertThrows(AssociationException.class, () -> b.associateWith(Address.class));
    }
}
