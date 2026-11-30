package id.ac.omibat.web;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public class CaregiverQueries {
  private final JdbcTemplate db;

  public CaregiverQueries(JdbcTemplate db) { this.db = db; }

  public List<Map<String,Object>> connectedParents(String child) {
    return db.queryForList(
      "SELECT o.nik_ortu,o.nama_ortu FROM hubungan_keluarga h JOIN orang_tua o ON o.nik_ortu=h.nik_ortu WHERE h.nik_anak=? ORDER BY o.nama_ortu",
      child);
  }
}
