package com.flagkit.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class ConsoleStore {
    private final EntityManager em;

    public ConsoleStore(EntityManager em) {
        this.em = em;
    }

    @Transactional
    public ConsoleUserRow insertUser(String email, String passwordHash, String firstName, String lastName) {
        ConsoleUserRow row = new ConsoleUserRow();
        row.email = email;
        row.passwordHash = passwordHash;
        row.firstName = firstName == null ? "" : firstName;
        row.lastName = lastName == null ? "" : lastName;
        em.persist(row);
        em.flush();
        return row;
    }

    @Transactional(readOnly = true)
    public Optional<ConsoleUserRow> userByEmail(String email) {
        List<ConsoleUserRow> rows = em.createQuery(
                        "select u from ConsoleUserRow u where u.email = :email", ConsoleUserRow.class)
                .setParameter("email", email)
                .getResultList();
        return rows.stream().findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<ConsoleUserRow> user(long id) {
        return Optional.ofNullable(em.find(ConsoleUserRow.class, id));
    }

    @Transactional
    public void updateUser(ConsoleUserRow user) {
        em.merge(user);
    }

    @Transactional
    public ConsoleDocRow insert(String kind, String parentKey, Long ownerUser, String lookupKey, String body) {
        ConsoleDocRow row = new ConsoleDocRow();
        row.kind = kind;
        row.parentKey = parentKey;
        row.ownerUser = ownerUser;
        row.lookupKey = lookupKey;
        row.body = body;
        em.persist(row);
        em.flush();
        return row;
    }

    @Transactional
    public void update(ConsoleDocRow row, String body, String lookupKey) {
        row.body = body;
        if (lookupKey != null) {
            row.lookupKey = lookupKey;
        }
        em.merge(row);
    }

    @Transactional(readOnly = true)
    public Optional<ConsoleDocRow> doc(long id) {
        return Optional.ofNullable(em.find(ConsoleDocRow.class, id));
    }

    @Transactional(readOnly = true)
    public Optional<ConsoleDocRow> byLookup(String lookupKey) {
        return query("select d from ConsoleDocRow d where d.lookupKey = :key", "key", lookupKey).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public List<ConsoleDocRow> list(String kind, String parentKey) {
        if (parentKey == null) {
            return em.createQuery("select d from ConsoleDocRow d where d.kind = :kind order by d.id", ConsoleDocRow.class)
                    .setParameter("kind", kind)
                    .getResultList();
        }
        return em.createQuery(
                        "select d from ConsoleDocRow d where d.kind = :kind and d.parentKey = :parent order by d.id",
                        ConsoleDocRow.class)
                .setParameter("kind", kind)
                .setParameter("parent", parentKey)
                .getResultList();
    }

    @Transactional(readOnly = true)
    public boolean member(long userId, long organisationId) {
        return !em.createQuery(
                        "select d from ConsoleDocRow d where d.kind = 'membership' and d.parentKey = :parent and d.lookupKey = :lookup",
                        ConsoleDocRow.class)
                .setParameter("parent", "user:" + userId)
                .setParameter("lookup", "org:" + organisationId)
                .getResultList()
                .isEmpty();
    }

    @Transactional
    public void delete(ConsoleDocRow row) {
        em.remove(em.contains(row) ? row : em.merge(row));
    }

    private List<ConsoleDocRow> query(String jpql, String name, String value) {
        TypedQuery<ConsoleDocRow> query = em.createQuery(jpql, ConsoleDocRow.class);
        query.setParameter(name, value);
        return query.getResultList();
    }
}
