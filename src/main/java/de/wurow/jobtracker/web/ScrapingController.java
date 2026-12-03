package de.wurow.jobtracker.web;


import de.wurow.jobtracker.ScrapingService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scraping")
public class ScrapingController {

    private final ScrapingService scrapingService;


    public ScrapingController(ScrapingService scrapingService) {
        this.scrapingService = scrapingService;
    }

    @PostMapping("/run")
    public ScrapingResponse run() {
        return new ScrapingResponse(scrapingService.run());
    }
}
