package id.ac.omibat.web;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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

  public List<Map<String, Object>> parentsWithSchedules(String child) {
    List<Map<String, Object>> parents = db.queryForList("""
      SELECT o.nik_ortu,o.nama_ortu,h.hubungan
      FROM hubungan_keluarga h JOIN orang_tua o ON o.nik_ortu=h.nik_ortu
      WHERE h.nik_anak=? ORDER BY o.nama_ortu
      """, child);
    List<Map<String, Object>> schedules = db.queryForList("""
      SELECT j.nik_ortu,j.id_jadwal,ob.nama_obat,ob.satuan,j.dosis,j.frekuensi,
             j.aturan_minum,j.jam_jadwal
      FROM jadwal_obat j JOIN master_obat ob ON ob.id_obat=j.id_obat
      JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
      WHERE h.nik_anak=? ORDER BY j.nik_ortu,j.jam_jadwal
      """, child);
    Map<String, List<Map<String, Object>>> schedulesByParent = new HashMap<>();
    for (Map<String, Object> schedule : schedules) {
      String parentNik = (String) schedule.get("nik_ortu");
      schedulesByParent.computeIfAbsent(parentNik, key -> new ArrayList<>()).add(schedule);
    }

    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> parent : parents) {
      Map<String, Object> parentWithSchedules = new LinkedHashMap<>(parent);
      String parentNik = (String) parent.get("nik_ortu");
      parentWithSchedules.put("schedules", schedulesByParent.getOrDefault(parentNik, List.of()));
      result.add(parentWithSchedules);
    }
    return result;
  }

  public List<Map<String, Object>> parentsWithControls(String child) {
    List<Map<String, Object>> parents = db.queryForList("""
      SELECT o.nik_ortu,o.nama_ortu,h.hubungan
      FROM hubungan_keluarga h JOIN orang_tua o ON o.nik_ortu=h.nik_ortu
      WHERE h.nik_anak=? ORDER BY o.nama_ortu
      """, child);
    List<Map<String, Object>> controls = db.queryForList("""
      SELECT k.nik_ortu,k.id_kontrol,k.dokter_poli,k.tgl_kontrol,f.nama_faskes
      FROM jadwal_kontrol k JOIN master_faskes f ON f.id_faskes=k.id_faskes
      JOIN hubungan_keluarga h ON h.nik_ortu=k.nik_ortu
      WHERE h.nik_anak=? ORDER BY k.nik_ortu,k.tgl_kontrol
      """, child);
    Map<String, List<Map<String, Object>>> controlsByParent = new HashMap<>();
    for (Map<String, Object> control : controls) {
      String parentNik = (String) control.get("nik_ortu");
      controlsByParent.computeIfAbsent(parentNik, key -> new ArrayList<>()).add(control);
    }

    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> parent : parents) {
      Map<String, Object> parentWithControls = new LinkedHashMap<>(parent);
      String parentNik = (String) parent.get("nik_ortu");
      parentWithControls.put("controls", controlsByParent.getOrDefault(parentNik, List.of()));
      result.add(parentWithControls);
    }
    return result;
  }
}
