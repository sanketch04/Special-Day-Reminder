package com.sdr.dao;

import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;

import org.hibernate.SessionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.sdr.entity.Admin;
import com.sdr.entity.AdminEvent;

@Repository
@Transactional
public class AdminDAOImpl implements AdminDAO {

    @Autowired
    private SessionFactory sessionFactory;

    @Override
    public void save(Admin admin) {
        sessionFactory.getCurrentSession().save(admin);
    }

    @Override
    public Admin findByEmail(String email) {
        return sessionFactory.getCurrentSession()
                .createQuery("FROM Admin WHERE email = :email AND active = true", Admin.class)
                .setParameter("email", email)
                .uniqueResult();
    }

    @Override
    public List<AdminEvent> getAll() {
        return sessionFactory.getCurrentSession()
                .createQuery("FROM AdminEvent WHERE active = true", AdminEvent.class)
                .list();
    }

    @Override
    public long countUsers() {
        return (long) sessionFactory.getCurrentSession()
                .createQuery("select count(u.id) from User u")
                .uniqueResult();
    }

    @Override
    public long countEvents() {
        return (long) sessionFactory.getCurrentSession()
                .createQuery("select count(e.id) from Event e")
                .uniqueResult();
    }

    @Override
    public long countSceduledEvent() {
        return (long) sessionFactory.getCurrentSession()
                .createQuery("select count(e.id) from ScheduledEmail e")
                .uniqueResult();
    }

    @Override
    public long countAdminEvents() {
        return (long) sessionFactory.getCurrentSession()
                .createQuery("select count(e.id) from AdminEvent e")
                .uniqueResult();
    }

    @Override
    public long countDayPlanned() {
        return (long) sessionFactory.getCurrentSession()
                .createQuery("select count(e.id) from DayPlanner e")
                .uniqueResult();
    }

    @Override
    public void save(AdminEvent event) {
        sessionFactory.getCurrentSession().saveOrUpdate(event);
    }

    @Override
    public void delete(int id) {
        AdminEvent event = sessionFactory.getCurrentSession().get(AdminEvent.class, id);
        if (event != null) {
            sessionFactory.getCurrentSession().delete(event);
        }
    }

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Admin findById(int id) {
        return entityManager.find(Admin.class, id);
    }

    @Override
    public void update(Admin admin) {
        entityManager.merge(admin);
    }
}
