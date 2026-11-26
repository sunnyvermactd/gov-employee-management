package com.gov.ems.controller.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.gov.ems.entity.Caste;
import com.gov.ems.entity.Designation;
import com.gov.ems.entity.District;
import com.gov.ems.entity.Location;
import com.gov.ems.entity.Skill;
import com.gov.ems.entity.State;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.entity.OfficeTypeMaster;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.repository.OfficeTypeMasterRepository;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.DistrictRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.repository.SkillRepository;
import com.gov.ems.repository.StateRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/admin/masters")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class MasterAdminWebController {
    private final DesignationRepository designationRepository;
    private final CasteRepository casteRepository;
    private final OfficeMasterRepository officeRepository;
    private final OfficeTypeMasterRepository officeTypeRepository;
    private final LocationRepository locationRepository;
    private final SkillRepository skillRepository;
    private final StateRepository stateRepository;
    private final DistrictRepository districtRepository;

    @GetMapping
    public String index(@RequestParam(defaultValue = "office") String type,
                        @RequestParam(required = false) Long editId, Model model) {
        String t = normalize(type);
        Map<String, String> labels = masters();
        model.addAttribute("type", t);
        model.addAttribute("masters", labels);
        model.addAttribute("masterTitle", labels.get(t));
        model.addAttribute("user", org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication() != null
                ? org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getPrincipal() : null);
        load(model, t);
        if (editId != null) model.addAttribute("editRecord", find(t, editId));
        return "admin/master-list";
    }

    @PostMapping("/{type}/save")
    public String save(@PathVariable String type, @RequestParam Map<String, String> p, RedirectAttributes ra) {
        String t = normalize(type);
        try {
            Long id = blank(p.get("id")) ? null : Long.valueOf(p.get("id"));
            switch (t) {
                case "officeType" -> {
                    OfficeTypeMaster x = id == null ? new OfficeTypeMaster() : officeTypeRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase());
                    x.setName(required(p, "name"));
                    x.setDisplayOrder(integer(p.get("displayOrder")));
                    x.setActive(true);
                    officeTypeRepository.save(x);
                }
                case "office" -> {
                    OfficeMaster x = id == null ? new OfficeMaster() : officeRepository.findById(id).orElseThrow();
                    x.setOfficeCode(required(p, "code").toUpperCase());
                    x.setOfficeName(required(p, "name"));
                    Long typeId = blank(p.get("officeTypeId")) ? null : Long.valueOf(p.get("officeTypeId"));
                    if (typeId == null) throw new IllegalArgumentException("Office Type is required.");
                    x.setOfficeType(officeTypeRepository.findById(typeId).orElseThrow());
                    x.setDisplayOrder(integer(p.get("displayOrder")));
                    x.setActive(true);
                    officeRepository.save(x);
                }
                case "designation" -> {
                    Designation x = id == null ? new Designation() : designationRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase()); x.setName(required(p, "name"));
                    x.setDescription(p.get("description")); x.setDisplayOrder(integer(p.get("displayOrder"))); x.setActive(true);
                    designationRepository.save(x);
                }
                case "caste" -> {
                    Caste x = id == null ? new Caste() : casteRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase()); x.setName(required(p, "name"));
                    x.setDescription(p.get("description")); x.setDisplayOrder(integer(p.get("displayOrder"))); x.setActive(true);
                    casteRepository.save(x);
                }
                case "skill" -> {
                    Skill x = id == null ? new Skill() : skillRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase()); x.setName(required(p, "name"));
                    x.setDescription(p.get("description")); x.setDisplayOrder(integer(p.get("displayOrder"))); x.setActive(true);
                    skillRepository.save(x);
                }
                case "location" -> {
                    Location x = id == null ? new Location() : locationRepository.findById(id).orElseThrow();
                    x.setLocationCode(required(p, "code").toUpperCase()); x.setLocationName(required(p, "name"));
                    x.setLocationType(p.get("locationType"));
                    x.setParentLocation(blank(p.get("parentId")) ? null : locationRepository.findById(Long.valueOf(p.get("parentId"))).orElseThrow());
                    x.setActive(true); locationRepository.save(x);
                }
                case "state" -> {
                    State x = id == null ? new State() : stateRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase()); x.setName(required(p, "name")); x.setActive(true); stateRepository.save(x);
                }
                case "district" -> {
                    District x = id == null ? new District() : districtRepository.findById(id).orElseThrow();
                    x.setCode(required(p, "code").toUpperCase()); x.setName(required(p, "name")); x.setActive(true); districtRepository.save(x);
                }
                default -> throw new IllegalArgumentException("Unsupported master: " + type);
            }
            ra.addFlashAttribute("successMessage", title(t) + " saved successfully.");
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage() != null ? ex.getMessage() : "Unable to save master data.");
        }
        return "redirect:/admin/masters?type=" + t;
    }

    @PostMapping("/{type}/delete/{id}")
    public String delete(@PathVariable String type, @PathVariable Long id, RedirectAttributes ra) {
        String t = normalize(type);
        try {
            switch (t) {
                case "officeType" -> officeTypeRepository.findById(id).ifPresent(x -> { x.setActive(false); officeTypeRepository.save(x); });
                case "office" -> officeRepository.findById(id).ifPresent(x -> { x.setActive(false); officeRepository.save(x); });
                case "designation" -> designationRepository.findById(id).ifPresent(x -> { x.setActive(false); designationRepository.save(x); });
                case "caste" -> casteRepository.findById(id).ifPresent(x -> { x.setActive(false); casteRepository.save(x); });
                case "skill" -> skillRepository.findById(id).ifPresent(x -> { x.setActive(false); skillRepository.save(x); });
                case "location" -> locationRepository.findById(id).ifPresent(x -> { x.setActive(false); locationRepository.save(x); });
                case "state" -> stateRepository.findById(id).ifPresent(x -> { x.setActive(false); stateRepository.save(x); });
                case "district" -> districtRepository.findById(id).ifPresent(x -> { x.setActive(false); districtRepository.save(x); });
                default -> throw new IllegalArgumentException("Unsupported master: " + type);
            }
            ra.addFlashAttribute("successMessage", title(t) + " deactivated successfully.");
        } catch (Exception ex) {
            ra.addFlashAttribute("errorMessage", ex.getMessage() != null ? ex.getMessage() : "Unable to deactivate master data.");
        }
        return "redirect:/admin/masters?type=" + t;
    }

    private void load(Model m, String t) {
        m.addAttribute("officeTypes", officeTypeRepository.findAll());
        m.addAttribute("offices", officeRepository.findAll());
        switch (t) {
            case "officeType" -> m.addAttribute("records", officeTypeRepository.findAll());
            case "office" -> m.addAttribute("records", officeRepository.findAll());
            case "designation" -> m.addAttribute("records", designationRepository.findAll());
            case "caste" -> m.addAttribute("records", casteRepository.findAll());
            case "skill" -> m.addAttribute("records", skillRepository.findAll());
            case "location" -> m.addAttribute("records", locationRepository.findAll());
            case "state" -> m.addAttribute("records", stateRepository.findAll());
            case "district" -> m.addAttribute("records", districtRepository.findAll());
        }
    }

    private Object find(String t, Long id) {
        return switch (t) {
            case "officeType" -> officeTypeRepository.findById(id).orElse(null);
            case "office" -> officeRepository.findById(id).orElse(null);
            case "designation" -> designationRepository.findById(id).orElse(null);
            case "caste" -> casteRepository.findById(id).orElse(null);
            case "skill" -> skillRepository.findById(id).orElse(null);
            case "location" -> locationRepository.findById(id).orElse(null);
            case "state" -> stateRepository.findById(id).orElse(null);
            case "district" -> districtRepository.findById(id).orElse(null);
            default -> null;
        };
    }

    private Map<String, String> masters() {
        Map<String, String> x = new LinkedHashMap<>();
        x.put("officeType", "Office Types"); x.put("office", "Offices"); x.put("designation", "Designations");
        x.put("caste", "Castes"); x.put("location", "Locations"); x.put("skill", "Skills"); x.put("state", "States"); x.put("district", "Districts");
        return x;
    }

    private String normalize(String s) {
        String value = s == null ? "" : s.trim();
        return masters().containsKey(value) ? value : "office";
    }
    private String required(Map<String, String> p, String key) { String v=p.get(key); if (blank(v)) throw new IllegalArgumentException(key+" is required."); return v.trim(); }
    private boolean blank(String v) { return v == null || v.trim().isEmpty(); }
    private boolean bool(String v, boolean d) { return blank(v) ? d : Boolean.parseBoolean(v); }
    private int integer(String v) { return blank(v) ? 0 : Integer.parseInt(v); }
    private String title(String t) { return masters().getOrDefault(t, t); }
}
