package citizen.ui;

import citizen.dao.LookupDAO;
import citizen.model.Citizen;
import citizen.model.City;
import citizen.util.AppTheme;

import javax.swing.*;

/**
 * City drop-down. The province is NOT chosen separately - it comes from the
 * selected city's row in the database, so city/province can never mismatch.
 */
final class CityCombo {
    private CityCombo() {}

    static JComboBox<City> create(String selectedCity, String selectedProvince) {
        JComboBox<City> cb = new JComboBox<>();
        cb.setFont(AppTheme.FONT_BODY);
        cb.addItem(new City(0, "— Select city —", null));
        try {
            for (City c : new LookupDAO().getCities()) {
                cb.addItem(c);
                if (c.getName().equalsIgnoreCase(selectedCity)
                        && (selectedProvince == null || c.getProvince().equalsIgnoreCase(selectedProvince)))
                    cb.setSelectedItem(c);
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null, "Could not load cities: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
        return cb;
    }

    /** Copies the chosen city + its province into the citizen (blank when nothing chosen). */
    static void applyTo(JComboBox<City> cb, Citizen citizen) {
        City c = (City) cb.getSelectedItem();
        if (c == null || c.isPlaceholder()) { citizen.setCity(""); citizen.setProvince(null); }
        else { citizen.setCity(c.getName()); citizen.setProvince(c.getProvince()); }
    }
}
