package com.airedis.controller;

import com.airedis.dao.mapper.*;
import com.airedis.entity.*;
import com.airedis.service.AircraftService;
import com.airedis.service.DispatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class DispatchController {

    @Autowired private DispatchService dispatchService;
    @Autowired private AircraftService aircraftService;
    @Autowired private UserMapper userMapper;
    @Autowired private SensorDataMapper sensorDataMapper;
    @Autowired private SensorMapper sensorMapper;
    @Autowired private SystemStatusMapper systemStatusMapper;
    @Autowired private FlightMapper flightMapper;
    @Autowired private DispatchRecordMapper dispatchRecordMapper;

    private boolean adminAuthed = false;

    private static final String[] METRICS = {
        "brake_temp","amb_temp","hum","baro_pressure","rainfall","vis","vib","tilt","magnet_close","smoke","flame",
        "w601_temp","w601_hum"
    };

    // ========== Auth ==========
    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        return dispatchService.login(body.getOrDefault("engineerId",""), body.getOrDefault("password",""));
    }

    @PostMapping("/auth/logout")
    public Map<String, Object> logout() { return dispatchService.logout(); }

    @GetMapping("/auth/current-operator")
    public Map<String, Object> currentOperator() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success", aircraftService.getCurrentOperator() != null);
        r.put("operator", aircraftService.getCurrentOperator());
        return r;
    }

    // ========== Flights ==========
    @GetMapping("/flights")
    public Map<String, Object> getFlights() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success", true);
        r.put("flights", dispatchService.getFlights());
        return r;
    }

    @PostMapping("/flights/add")
    public Map<String, Object> addFlight(@RequestBody Map<String, Object> body) {
        return dispatchService.addFlight(body);
    }

    @GetMapping("/aircrafts")
    public Map<String, Object> getAircrafts() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success", true);
        r.put("aircrafts", dispatchService.getAircrafts());
        return r;
    }

    // ========== Dispatch ==========
    @PostMapping("/dispatch/start")
    public Map<String, Object> startDispatch(@RequestBody Map<String, Object> body) {
        return dispatchService.startDispatch(
            (Integer) body.getOrDefault("deviceId", 1),
            (Integer) body.getOrDefault("flightId", 1),
            (Integer) body.getOrDefault("aircraftId", 1),
            (Integer) body.getOrDefault("opId", 1));
    }

    @PostMapping("/dispatch/confirm")
    public Map<String, Object> confirmDispatch(@RequestBody Map<String, Object> body) {
        return dispatchService.confirmDispatch((Integer) body.getOrDefault("dispatchId", 0));
    }

    @GetMapping("/dispatch/detail")
    public Map<String, Object> dispatchDetail(@RequestParam int dispatchId) {
        Map<String, Object> r = new LinkedHashMap<>();
        SystemStatus ss = systemStatusMapper.findByDispatchId(dispatchId);
        r.put("success", ss != null);
        r.put("data", ss);
        return r;
    }

    @GetMapping("/dispatch/records")
    public Map<String, Object> getRecords() {
        Map<String, Object> r = new LinkedHashMap<>();
        List<DispatchRecord> recs = dispatchService.getRecords();
        r.put("success", true);
        r.put("records", recs);
        return r;
    }

    // ========== Sensors ==========
    @GetMapping("/sensor/history")
    public Map<String, Object> getSensorHistory(@RequestParam String metric, @RequestParam(defaultValue = "5") int minutes) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success", true);
        r.put("data", dispatchService.getSensorHistory(metric, minutes));
        return r;
    }

    @GetMapping("/status/latest")
    public Map<String, Object> latestStatus() {
        Map<String, Object> r = new LinkedHashMap<>();
        Map<String, Object> sensors = new LinkedHashMap<>();
        for (String m : METRICS) {
            try {
                SensorData d = sensorDataMapper.findLatestByMetric(m);
                sensors.put(m, d != null ? d.getValue() : 0);
            } catch (Exception e) { sensors.put(m, 0); }
        }
        // threshold
        try {
            Sensor s = sensorMapper.findByMetric("brake_temp");
            sensors.put("threshold", s != null ? s.getNormalHigh() : 80);
        } catch (Exception e) { sensors.put("threshold", 80); }
        // system info
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("uptimeSeconds", (System.currentTimeMillis() - System.currentTimeMillis()) / 1000); // placeholder
        r.put("success", true);
        r.put("sensors", sensors);
        r.put("data", info);
        return r;
    }

    @GetMapping("/dispatch/stats")
    public Map<String, Object> dispatchStats() {
        Map<String, Object> r = new LinkedHashMap<>();
        // 待检测 = flight表中status为'已安排'的数量
        int pending = flightMapper.countScheduled();
        // 检测通过/失败 = dispatch_record表中的PASS和FAIL
        List<Map<String, Object>> rows = dispatchRecordMapper.countByStatus();
        int pass = 0, fail = 0;
        for (Map<String, Object> row : rows) {
            String st = (String) row.get("status");
            int cnt = ((Number) row.get("cnt")).intValue();
            if ("PASS".equals(st) || "CONFIRMED".equals(st)) pass += cnt;
            else if ("FAIL".equals(st)) fail += cnt;
        }
        r.put("success", true);
        r.put("pass", pass);
        r.put("fail", fail);
        r.put("pending", pending);
        return r;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("status", "UP");
        r.put("system", "airEdis v3.0");
        r.put("time", System.currentTimeMillis());
        return r;
    }

    // ========== Admin ==========
    @PostMapping("/admin/login")
    public Map<String, Object> adminLogin(@RequestBody Map<String, String> body) {
        Map<String, Object> r = new LinkedHashMap<>();
        if ("123456".equals(body.get("password"))) { adminAuthed = true; r.put("success", true); }
        else { r.put("success", false); r.put("message", "密码错误"); }
        return r;
    }

    @PostMapping("/admin/logout")
    public Map<String, Object> adminLogout() { adminAuthed = false; return Map.of("success", true); }

    @GetMapping("/admin/users")
    public Map<String, Object> getUsers() {
        Map<String, Object> r = new LinkedHashMap<>();
        if (!adminAuthed) { r.put("success", false); r.put("message", "请先登录"); return r; }
        r.put("success", true); r.put("users", userMapper.findAll());
        return r;
    }

    @PostMapping("/admin/users/add")
    public Map<String, Object> addUser(@RequestBody User op) {
        Map<String, Object> r = new LinkedHashMap<>();
        if (!adminAuthed) { r.put("success", false); r.put("message", "请先登录"); return r; }
        userMapper.insert(op);
        r.put("success", true);
        return r;
    }

    @PostMapping("/admin/users/update")
    public Map<String, Object> updateUser(@RequestBody User op) {
        Map<String, Object> r = new LinkedHashMap<>();
        if (!adminAuthed) { r.put("success", false); r.put("message", "请先登录"); return r; }
        userMapper.update(op);
        r.put("success", true);
        return r;
    }

    @PostMapping("/admin/users/delete")
    public Map<String, Object> deleteUser(@RequestBody Map<String, Object> body) {
        Map<String, Object> r = new LinkedHashMap<>();
        if (!adminAuthed) { r.put("success", false); r.put("message", "请先登录"); return r; }
        userMapper.delete((Integer) body.get("userId"));
        r.put("success", true);
        return r;
    }
}
