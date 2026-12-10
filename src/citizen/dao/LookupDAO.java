package citizen.dao;

import citizen.model.Category;
import citizen.model.City;
import citizen.util.DatabaseManager;

import java.sql.*;
import java.util.*;

/** Read-only access to the lookup tables (departments, categories, provinces). */
public class LookupDAO {

    public List<Category> getCategories() throws SQLException {
        String sql = "SELECT c.category_id, c.name, d.dept_id, d.name AS dept_name " +
                     "FROM categories c JOIN departments d ON d.dept_id = c.dept_id " +
                     "ORDER BY d.name, c.name";
        List<Category> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next())
                list.add(new Category(rs.getInt("category_id"), rs.getString("name"),
                                      rs.getInt("dept_id"), rs.getString("dept_name")));
        }
        return list;
    }

    /** All cities with their province - feeds the city drop-down (province is automatic). */
    public List<City> getCities() throws SQLException {
        String sql = "SELECT ct.city_id, ct.name, p.name AS province FROM cities ct " +
                     "JOIN provinces p ON p.province_id = ct.province_id ORDER BY ct.name, p.name";
        List<City> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next())
                list.add(new City(rs.getInt("city_id"), rs.getString("name"), rs.getString("province")));
        }
        return list;
    }

    public List<String> getProvinces() throws SQLException {
        List<String> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM provinces ORDER BY province_id")) {
            while (rs.next()) list.add(rs.getString(1));
        }
        return list;
    }

    /** Complaint totals per department (GROUP BY over a 3-table JOIN) – for the dashboard. */
    public LinkedHashMap<String, Integer> getComplaintsPerDepartment() throws SQLException {
        String sql = "SELECT d.name, COUNT(c.id) AS total FROM departments d " +
                     "LEFT JOIN categories cat ON cat.dept_id = d.dept_id " +
                     "LEFT JOIN complaints  c   ON c.category_id = cat.category_id " +
                     "GROUP BY d.dept_id, d.name ORDER BY total DESC, d.name";
        LinkedHashMap<String, Integer> m = new LinkedHashMap<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) m.put(rs.getString(1), rs.getInt(2));
        }
        return m;
    }
}
