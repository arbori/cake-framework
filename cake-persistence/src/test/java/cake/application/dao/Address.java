package cake.application.dao;

public class Address {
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
