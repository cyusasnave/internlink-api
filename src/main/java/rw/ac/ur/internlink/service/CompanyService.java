package rw.ac.ur.internlink.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import rw.ac.ur.internlink.domain.*;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyDashboard;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileResponse;
import rw.ac.ur.internlink.dto.CompanyDtos.CompanyProfileUpdate;
import rw.ac.ur.internlink.repo.ApplicationRepository;
import rw.ac.ur.internlink.repo.InternshipRepository;
import rw.ac.ur.internlink.repo.MessageRepository;

import java.time.Instant;

@Service
public class CompanyService {

    private final Lookup lookup;
    private final Mappers mappers;
    private final FileStorageService files;
    private final InternshipRepository internships;
    private final ApplicationRepository applications;
    private final MessageRepository messages;
    private final AnnouncementService announcements;

    public CompanyService(Lookup lookup, Mappers mappers, FileStorageService files, InternshipRepository internships,
                          ApplicationRepository applications, MessageRepository messages,
                          AnnouncementService announcements) {
        this.lookup = lookup;
        this.mappers = mappers;
        this.files = files;
        this.internships = internships;
        this.applications = applications;
        this.messages = messages;
        this.announcements = announcements;
    }

    @Transactional(readOnly = true)
    public CompanyProfileResponse profile(Long userId) {
        Company c = lookup.companyByUser(userId);
        return mappers.companyProfile(c, internships.findByCompanyIdOrderByCreatedAtDesc(c.getId()).size());
    }

    @Transactional
    public CompanyProfileResponse update(Long userId, CompanyProfileUpdate req) {
        Company c = lookup.companyByUser(userId);
        c.setName(req.name().trim());
        c.setDescription(InternshipService.blankToNull(req.description()));
        c.setWebsite(InternshipService.blankToNull(req.website()));
        c.setIndustry(req.industry() == null || req.industry().isBlank() ? null
                : Catalog.require(Catalog.INDUSTRIES, req.industry(), "industry"));
        c.setDistrict(req.district() == null || req.district().isBlank() ? null
                : Catalog.require(Catalog.DISTRICTS, req.district(), "district"));
        c.setAddress(InternshipService.blankToNull(req.address()));
        c.setPhone(InternshipService.blankToNull(req.phone()));
        c.setRegistrationNumber(InternshipService.blankToNull(req.registrationNumber()));
        return profile(userId);
    }

    @Transactional
    public CompanyProfileResponse uploadLogo(Long userId, MultipartFile file) {
        Company c = lookup.companyByUser(userId);
        String old = c.getLogoPath();
        c.setLogoPath(files.storeLogo(c.getId(), file));
        files.delete(old);
        return profile(userId);
    }

    @Transactional(readOnly = true)
    public CompanyDashboard dashboard(Long userId) {
        Company c = lookup.companyByUser(userId);
        Long id = c.getId();
        var recent = applications.findByInternshipCompanyIdOrderByUpdatedAtDesc(id).stream()
                .limit(6).map(a -> mappers.application(a, true)).toList();
        return new CompanyDashboard(c.getName(), c.getVerificationStatus(), c.getVerificationNote(),
                internships.countByCompanyIdAndStatus(id, InternshipStatus.OPEN),
                applications.countByInternshipCompanyId(id),
                applications.countByInternshipCompanyIdAndStatus(id, ApplicationStatus.SUBMITTED),
                applications.countByInternshipCompanyIdAndStatusAndInterviewAtAfter(id, ApplicationStatus.INTERVIEW,
                        Instant.now()),
                applications.countByInternshipCompanyIdAndStatus(id, ApplicationStatus.ACCEPTED),
                recent, announcements.activeFor(Role.COMPANY), messages.unreadForCompany(userId));
    }
}
