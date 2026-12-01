package com.garden.planting.household;

import com.garden.planting.common.BlockedException;
import com.garden.planting.common.NotFoundException;
import com.garden.planting.common.ReviewRequiredException;
import com.garden.planting.common.StaleRevisionException;
import com.garden.planting.common.ValidationException;
import com.garden.planting.household.HouseholdRepository.Assignment;
import com.garden.planting.household.HouseholdRepository.Household;
import com.garden.planting.household.HouseholdRepository.Row;
import com.garden.planting.household.HouseholdRepository.SearchField;
import com.garden.planting.household.HouseholdRepository.Similar;
import com.garden.planting.household.HouseholdRepository.Zone;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Household registration (Member 1). Rules and messages follow crud.Member1HouseholdsCRUD. */
@Service
public class HouseholdService {

    static final Pattern CODE_RE = Pattern.compile("^[A-Za-z0-9]{1,5}$");               // household / zone code format
    static final Pattern MOBILE_RE = Pattern.compile("^\\+?[0-9][0-9 \\-]{5,22}$");     // optional mobile format

    public record Detail(Household household, List<Assignment> assignments) {
    }

    public record NewHousehold(String code, LocalDate registered, String label, String contact, String mobile,
                               String address, String zoneCode, String zoneLabel,
                               boolean confirmSimilar, boolean confirmNewZone) {
    }

    public record ContactChange(String contact, String mobile, String address, Integer revNo) {
    }

    public record ZoneRename(String name, Integer revNo, boolean confirmAll) {
    }

    private final HouseholdRepository repo;
    private final Clock clock;

    public HouseholdService(HouseholdRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Row> search(SearchField field, String term) {
        return repo.search(field == null ? SearchField.ANY : field, term == null ? "" : term.trim());
    }

    @Transactional(readOnly = true)
    public Detail detail(String code) {
        String c = code.trim().toUpperCase();
        Household h = repo.load(c).orElseThrow(() -> new NotFoundException("Household " + c + " was not found."));
        return new Detail(h, repo.history(c));
    }

    @Transactional
    public Detail create(NewHousehold in) {
        String code = trim(in.code()).toUpperCase();
        String label = trim(in.label());
        String contact = trim(in.contact());
        String mobile = trim(in.mobile());
        String address = trim(in.address());
        String zcode = trim(in.zoneCode()).toUpperCase();
        String zlabel = trim(in.zoneLabel());

        // Required values and lengths (the console's ask() checks)
        List<String> problems = new ArrayList<>();
        required(problems, "Household number", code, 5);
        if (in.registered() == null) {
            problems.add("Registration date: this value is required; blank is not accepted.");
        }
        required(problems, "Household label", label, 100);
        required(problems, "Contact name", contact, 100);
        if (mobile.length() > 24) {
            problems.add("Mobile number: maximum 24 characters (you entered " + mobile.length() + ").");
        } else if (!mobile.isEmpty() && !MOBILE_RE.matcher(mobile).matches()) {
            problems.add("Mobile may contain digits, spaces, '-' and an optional leading '+'.");
        }
        required(problems, "Address", address, 100);
        required(problems, "Neighborhood code", zcode, 5);
        required(problems, "Matching neighborhood label", zlabel, 100);
        if (!code.isEmpty() && code.length() <= 5 && !CODE_RE.matcher(code).matches()) {
            problems.add("Household number must be 1-5 letters/digits.");
        }
        if (!zcode.isEmpty() && zcode.length() <= 5 && !CODE_RE.matcher(zcode).matches()) {
            problems.add("Neighborhood code must be 1-5 letters/digits.");
        }
        if (in.registered() != null && in.registered().isAfter(LocalDate.now(clock))) {
            problems.add("Registration date cannot be in the future.");
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("Not saved.", problems);
        }

        // Similar-name review prompt (not an automatic duplicate finding)
        if (!in.confirmSimilar()) {
            List<Similar> sim = repo.similar(label, contact);
            if (!sim.isEmpty()) {
                throw new ReviewRequiredException("Similar existing names were found (review only). "
                        + "Is this still a different household?", "confirmSimilar",
                        sim.stream().map(s -> s.code() + " · " + s.label() + " · " + s.contact() + " · " + s.address())
                                .toList());
            }
        }

        // Duplicate household number check (locked row read)
        if (repo.lockExisting(code)) {
            throw new ValidationException("Household number " + code + " already exists.");
        }

        // Neighborhood: existing code must keep its current label; new code is created after confirmation
        var current = repo.lockZoneName(zcode);
        if (current.isPresent()) {
            if (!current.get().equals(zlabel)) {
                throw new ValidationException("Neighborhood code " + zcode + " is already in use with the label '"
                        + current.get() + "'. Use that label, or correct it under Neighborhoods.");
            }
        } else {
            var d = repo.zoneWithName(zlabel);
            if (d.isPresent()) {
                throw new ValidationException("The label '" + zlabel + "' already belongs to code " + d.get() + ".");
            }
            if (!in.confirmNewZone()) {
                throw new ReviewRequiredException("Neighborhood " + zcode + " does not exist. Create it as '"
                        + zlabel + "'?", "confirmNewZone", List.of());
            }
            repo.insertZone(zcode, zlabel);
        }

        repo.insert(code, in.registered(), label, contact, mobile.isEmpty() ? null : mobile, address, zcode);
        return detail(code);
    }

    /** Communication details only; the household number is protected. */
    @Transactional
    public Detail updateContact(String code, ContactChange in) {
        Household h = detail(code).household();
        String contact = trim(in.contact());
        String mobile = trim(in.mobile());
        String address = trim(in.address());
        List<String> problems = new ArrayList<>();
        required(problems, "Contact name", contact, 100);
        if (mobile.length() > 24) {
            problems.add("Mobile number: maximum 24 characters (you entered " + mobile.length() + ").");
        } else if (!mobile.isEmpty() && !MOBILE_RE.matcher(mobile).matches()) {
            problems.add("Invalid mobile format.");
        }
        required(problems, "Address", address, 100);
        if (in.revNo() == null) {
            problems.add("The loaded revision number is required.");
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("Not saved.", problems);
        }
        String newMobile = mobile.isEmpty() ? null : mobile;
        // Save with revision check (optimistic locking) and revision increment
        if (repo.updateContact(h.code(), contact, newMobile, address, in.revNo()) != 1) {
            throw new StaleRevisionException("Record was changed or removed by someone else. Reload it and try again.");
        }
        return detail(h.code());
    }

    /** Erroneous, unreferenced registrations only. */
    @Transactional
    public void delete(String code, Integer revNo) {
        Household h = detail(code).household();
        if (revNo == null) {
            throw new ValidationException("The loaded revision number is required.");
        }
        // Block if any assignment refers to the household
        if (repo.hasAssignments(h.code())) {
            throw new BlockedException("Deletion blocked: assignments refer to this household.");
        }
        if (repo.delete(h.code(), revNo) != 1) {
            throw new StaleRevisionException("Record changed or already removed. Reload and retry.");
        }
    }

    @Transactional(readOnly = true)
    public List<Zone> zones() {
        return repo.zones();
    }

    /** Neighborhood label correction (coordinated validation): one update keeps every household consistent. */
    @Transactional
    public List<Zone> renameZone(String zoneCode, ZoneRename in) {
        String code = trim(zoneCode).toUpperCase();
        Zone z = repo.zones().stream().filter(x -> x.code().equals(code)).findFirst()
                .orElseThrow(() -> new NotFoundException("Unknown neighborhood code."));
        String nl = trim(in.name());
        List<String> problems = new ArrayList<>();
        required(problems, "New label", nl, 100);
        if (in.revNo() == null) {
            problems.add("The loaded revision number is required.");
        }
        if (!problems.isEmpty()) {
            throw new ValidationException("Not saved.", problems);
        }
        // Reject a label already used by another neighborhood
        var d = repo.otherZoneWithName(nl, code);
        if (d.isPresent()) {
            throw new ValidationException("Label already used by neighborhood " + d.get() + ".");
        }
        if (!in.confirmAll()) {
            throw new ReviewRequiredException("This changes the label for ALL " + z.households()
                    + " household(s) in " + code + ". Proceed?", "confirmAll", List.of());
        }
        if (repo.renameZone(code, nl, in.revNo()) != 1) {
            throw new StaleRevisionException("Neighborhood changed by someone else. Reload and retry.");
        }
        return repo.zones();
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    // Blank is never accepted for required values; enforces max length
    private static void required(List<String> problems, String name, String value, int maxLen) {
        if (value.isEmpty()) {
            problems.add(name + ": this value is required; blank is not accepted.");
        } else if (value.length() > maxLen) {
            problems.add(name + ": maximum " + maxLen + " characters (you entered " + value.length() + ").");
        }
    }
}
