package citizen.model;

/** A city together with its province (from the cities + provinces tables). */
public class City {
    private final int    id;
    private final String name;
    private final String province;

    public City(int id, String name, String province) {
        this.id = id; this.name = name; this.province = province;
    }
    public int    getId()       { return id; }
    public String getName()     { return name; }
    public String getProvince() { return province; }

    /** id 0 = the "no city selected" placeholder. */
    public boolean isPlaceholder() { return id == 0; }

    @Override public String toString() {
        return isPlaceholder() ? name : name + "  (" + province + ")";
    }
}
