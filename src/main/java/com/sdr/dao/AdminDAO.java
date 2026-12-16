package com.sdr.dao;

import java.util.List;

import com.sdr.entity.Admin;
import com.sdr.entity.AdminEvent;

public interface AdminDAO {
    void save(Admin admin);
    Admin findByEmail(String email);
    List<AdminEvent> getAll();
    void save(AdminEvent event);
    void delete(int id);
    long countUsers();
    long countEvents();
    Admin findById(int id);
    void update(Admin admin);
    long countSceduledEvent();
    long countAdminEvents();
    long countDayPlanned();
}
