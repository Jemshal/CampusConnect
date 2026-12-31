package com.campusconnect.service;

import com.campusconnect.dto.Forms.CatalogForm;
import com.campusconnect.dto.Views.Item;
import com.campusconnect.entity.*;
import com.campusconnect.enums.Role;
import com.campusconnect.repository.*;
import static com.campusconnect.exception.CampusException.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class Catalog {
    public enum Kind { DEPARTMENTS, CATEGORIES, VENUES, RESOURCES }

    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final VenueRepository venues;
    private final ResourceRepository resources;
    private final Accounts accounts;
    private final Journal journal;

    public Catalog(DepartmentRepository departments, CategoryRepository categories, VenueRepository venues,
                   ResourceRepository resources, Accounts accounts, Journal journal) {
        this.departments = departments;
        this.categories = categories;
        this.venues = venues;
        this.resources = resources;
        this.accounts = accounts;
        this.journal = journal;
    }

    public List<Item> list(Kind kind, boolean onlyActive) {
        List<Item> items = switch (kind) {
            case DEPARTMENTS -> departments.findAllByOrderByName().stream().map(this::item).toList();
            case CATEGORIES -> categories.findAllByOrderByName().stream().map(this::item).toList();
            case VENUES -> venues.findAllByOrderByName().stream().map(this::item).toList();
            case RESOURCES -> resources.findAllByOrderByName().stream().map(this::item).toList();
        };
        return onlyActive ? items.stream().filter(Item::active).toList() : items;
    }

    @Transactional
    public Item save(String email, Kind kind, Long id, CatalogForm form) {
        Account admin = accounts.require(email, Role.ADMIN);
        String name = form.name().strip();
        String description = form.description() == null ? "" : form.description().strip();
        Item result = switch (kind) {
            case DEPARTMENTS -> {
                Department d = id == null ? new Department() : departments.findById(id).orElseThrow(() -> missing("Department"));
                d.name = name;
                d.active = form.active();
                yield item(departments.save(d));
            }
            case CATEGORIES -> {
                Category c = id == null ? new Category() : categories.findById(id).orElseThrow(() -> missing("Category"));
                c.name = name;
                c.active = form.active();
                yield item(categories.save(c));
            }
            case VENUES -> {
                if (form.capacity() == null || description.isBlank() || description.length() > 180) {
                    throw invalid("Enter venue capacity and a location of up to 180 characters.");
                }
                Venue v = id == null ? new Venue() : venues.lock(id).orElseThrow(() -> missing("Venue"));
                v.name = name;
                v.location = description;
                v.capacity = form.capacity();
                v.active = form.active();
                yield item(venues.save(v));
            }
            case RESOURCES -> {
                Resource r = id == null ? new Resource() : resources.lock(id).orElseThrow(() -> missing("Resource"));
                r.name = name;
                r.description = description;
                r.active = form.active();
                yield item(resources.save(r));
            }
        };
        journal.audit(admin, "CATALOG_UPDATED", kind + " #" + result.id());
        return result;
    }

    private Item item(Department d) { return new Item(d.id, d.name, "", null, d.active); }
    private Item item(Category c) { return new Item(c.id, c.name, "", null, c.active); }
    private Item item(Venue v) { return new Item(v.id, v.name, v.location, v.capacity, v.active); }
    private Item item(Resource r) { return new Item(r.id, r.name, r.description, null, r.active); }
}
