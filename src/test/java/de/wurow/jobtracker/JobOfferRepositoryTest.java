package de.wurow.jobtracker;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class JobOfferRepositoryTest {

    @Autowired
    private JobOfferRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private JobOffer offer(String id) {
        return new JobOffer("test:" + id, id, "Testfirma", "Testort", "https://www.google.com/", LocalDate.of(2026, 1, 1), "test");
    }

    @Test
    void findOfferByStatus() {
        JobOffer neu = offer("arbeitsagentur:1");
        JobOffer interessant = offer("arbeitsagentur:2");

        interessant.changeStatus(OfferStatus.INTERESSANT);

        repository.saveAll(List.of(neu, interessant));

        List<JobOffer> result = repository.findByStatus(OfferStatus.INTERESSANT);

        assertThat(result).containsExactly(interessant);
    }

    @Test
    void returnsEmptyListWhenNoOfferHasStatus() {
        repository.save(offer("arbeitsagentur:1"));

        List<JobOffer> result = repository.findByStatus(OfferStatus.BEWORBEN);

        assertThat(result).isEmpty();
    }

    @Test
    void newOfferStartsWithStatusNew() {
        repository.save(offer("arbeitsagentur:1"));

        entityManager.flush();
        entityManager.clear();

        JobOffer loaded = repository.findById("test:arbeitsagentur:1").orElseThrow();

        assertThat(loaded.getStatus()).isEqualTo(OfferStatus.NEU);
    }

    @Test
    void persistsAllFieldsOfOffer() {
        repository.save(offer("arbeitsagentur:1"));

        entityManager.flush();
        entityManager.clear();

        JobOffer loaded = repository.findById("test:arbeitsagentur:1").orElseThrow();

        assertThat(loaded.getId()).isEqualTo("test:arbeitsagentur:1");
        assertThat(loaded.getTitel()).isEqualTo("arbeitsagentur:1");
        assertThat(loaded.getFirma()).isEqualTo("Testfirma");
        assertThat(loaded.getOrt()).isEqualTo("Testort");
        assertThat(loaded.getLink()).isEqualTo("https://www.google.com/");
        assertThat(loaded.getVeroeffentlichtAm()).isEqualTo(LocalDate.of(2026,1,1));
        assertThat(loaded.getQuelle()).isEqualTo("test");
    }
}