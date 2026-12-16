package com.sdr.service;

import java.util.List;
import java.util.Locale;

import org.springframework.transaction.annotation.Transactional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.sdr.allUtils.PasswordUtil;
import com.sdr.dao.AdminDAO;
import com.sdr.entity.Admin;
import com.sdr.entity.AdminEvent;

@Service
@Transactional
public class AdminService {

    @Autowired
    private AdminDAO adminDAO;

    public Admin login(String email, String password) {
        if (email == null || password == null) {
            return null;
        }

        Admin admin = adminDAO.findByEmail(email.trim().toLowerCase(Locale.ROOT));
        if (admin == null || !admin.isActive()) {
            return null;
        }

        String storedPassword = admin.getPassword();
        if (PasswordUtil.isBcryptHash(storedPassword)) {
            return PasswordUtil.checkPassword(password, storedPassword) ? admin : null;
        }

        // One-time compatibility migration for legacy plaintext admin credentials.
        // A successful login immediately replaces the old value with BCrypt.
        if (storedPassword != null && storedPassword.equals(password)) {
            admin.setPassword(PasswordUtil.hashPassword(password));
            adminDAO.update(admin);
            return admin;
        }

        return null;
    }

    public List<AdminEvent> getAll() {
        return adminDAO.getAll();
    }

    public void save(AdminEvent event) {
        adminDAO.save(event);
    }

    public void delete(int id) {
        adminDAO.delete(id);
    }

    public long countUsers() {
        return adminDAO.countUsers();
    }

    public long countEvents() {
        return adminDAO.countEvents();
    }

    public long countScheduledEmail() {
        return adminDAO.countSceduledEvent();
    }

    public long countAdminEvents() {
        return adminDAO.countAdminEvents();
    }

    public long countDayPlanner() {
        return adminDAO.countDayPlanned();
    }

    public void update(Admin admin) {
        adminDAO.update(admin);
    }
}
