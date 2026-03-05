package com.wholesale.platform.config;

import com.wholesale.platform.entity.City;
import com.wholesale.platform.entity.Country;
import com.wholesale.platform.entity.Factory;
import com.wholesale.platform.entity.Category;
import com.wholesale.platform.entity.Product;
import com.wholesale.platform.entity.Role;
import com.wholesale.platform.entity.User;
import com.wholesale.platform.repository.CityRepository;
import com.wholesale.platform.repository.CountryRepository;
import com.wholesale.platform.repository.FactoryRepository;
import com.wholesale.platform.repository.CategoryRepository;
import com.wholesale.platform.repository.ProductRepository;
import com.wholesale.platform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Set;
import java.util.HashSet;
import java.util.Collections;
import java.util.stream.Collectors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.UUID;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;
    private final FactoryRepository factoryRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Value("${app.admin.password-file}")
    private String adminPasswordFile;

    @Override
    public void run(String... args) {
        seedSuperManager();
        seedManagers();
        seedCountriesAndCities();
        seedFactoriesAndProducts();
    }

    private void seedManagers() {
        final int targetManagers = 20;
        final int targetDisabledManagers = 5;
        final String defaultPassword = "Manager123!";

        List<User> allUsers = userRepository.findAll();
        List<User> managers = allUsers.stream()
                .filter(user -> user.getRole() == Role.MANAGER)
                .collect(Collectors.toList());

        int existingManagers = managers.size();
        int existingDisabledManagers = (int) managers.stream()
                .filter(user -> user.isBlocked() || !user.isActive())
                .count();

        if (existingManagers >= targetManagers && existingDisabledManagers >= targetDisabledManagers) {
            log.info("Managers already seeded (managers={}, disabled={}), skipping", existingManagers, existingDisabledManagers);
            return;
        }

        int managersToCreate = Math.max(0, targetManagers - existingManagers);
        int disabledStillNeeded = Math.max(0, targetDisabledManagers - existingDisabledManagers);

        int created = 0;
        int createdDisabled = 0;
        int nextIndex = existingManagers + 1;

        while (created < managersToCreate) {
            String username = "manager" + nextIndex;
            String email = "manager" + nextIndex + "@wholesale-platform.com";
            nextIndex++;

            if (userRepository.existsByUsername(username) || userRepository.existsByEmail(email)) {
                continue;
            }

            boolean disabled = createdDisabled < disabledStillNeeded;
            User manager = User.builder()
                    .username(username)
                    .password(passwordEncoder.encode(defaultPassword))
                    .firstName("Manager")
                    .lastName(String.valueOf(nextIndex - 1))
                    .email(email)
                    .role(Role.MANAGER)
                    .mustChangePassword(false)
                    .active(!disabled)
                    .blocked(disabled)
                    .build();

            userRepository.save(manager);
            created++;
            if (disabled) {
                createdDisabled++;
            }
        }

        log.info("Manager seeding completed (created={}, disabledCreated={}, totalManagers={})",
                created, createdDisabled,
                userRepository.findAll().stream().filter(user -> user.getRole() == Role.MANAGER).count());
    }

    private void seedSuperManager() {
        if (userRepository.findByUsername("admin").isPresent()) {
            log.info("Super manager already exists, skipping creation");
            return;
        }

        String rawPassword = UUID.randomUUID().toString().replace("-", "") + "!Aa1";
        log.info("Creating super manager with username: admin");

        // Save raw password to file
        try {
            Path path = Paths.get(adminPasswordFile);
            Files.writeString(path, "Super Manager Credentials\n" +
                    "========================\n" +
                    "Username: admin\n" +
                    "Password: " + rawPassword + "\n");
            log.info("Admin password saved to: {}", path.toAbsolutePath());
        } catch (IOException e) {
            log.error("Failed to save admin password to file: {}", e.getMessage());
            log.info("ADMIN PASSWORD: {}", rawPassword);
        }

        User superManager = User.builder()
                .username("admin")
                .password(passwordEncoder.encode(rawPassword))
                .firstName("Super")
                .lastName("Manager")
                .email("admin@wholesale-platform.com")
                .role(Role.SUPER_MANAGER)
                .mustChangePassword(true)
                .active(true)
                .blocked(false)
                .build();

        userRepository.save(superManager);
        log.info("Super manager created successfully");
    }

    private void seedCountriesAndCities() {
        if (countryRepository.count() > 0) {
            log.info("Countries already seeded, skipping");
            return;
        }

        log.info("Seeding countries and cities...");

        // European countries with major cities
        Map<String, List<String>> countryCities = Map.ofEntries(
            Map.entry("Serbia|SRB", List.of("Belgrade", "Novi Sad", "Niš", "Kragujevac", "Subotica")),
            Map.entry("Germany|DEU", List.of("Berlin", "Munich", "Hamburg", "Frankfurt", "Cologne")),
            Map.entry("France|FRA", List.of("Paris", "Marseille", "Lyon", "Toulouse", "Nice")),
            Map.entry("Italy|ITA", List.of("Rome", "Milan", "Naples", "Turin", "Palermo")),
            Map.entry("Spain|ESP", List.of("Madrid", "Barcelona", "Valencia", "Seville", "Bilbao")),
            Map.entry("United Kingdom|GBR", List.of("London", "Manchester", "Birmingham", "Leeds", "Glasgow")),
            Map.entry("Netherlands|NLD", List.of("Amsterdam", "Rotterdam", "The Hague", "Utrecht", "Eindhoven")),
            Map.entry("Belgium|BEL", List.of("Brussels", "Antwerp", "Ghent", "Charleroi", "Liège")),
            Map.entry("Austria|AUT", List.of("Vienna", "Graz", "Linz", "Salzburg", "Innsbruck")),
            Map.entry("Switzerland|CHE", List.of("Zurich", "Geneva", "Basel", "Bern", "Lausanne")),
            Map.entry("Poland|POL", List.of("Warsaw", "Krakow", "Łódź", "Wrocław", "Poznań")),
            Map.entry("Czech Republic|CZE", List.of("Prague", "Brno", "Ostrava", "Plzeň", "Liberec")),
            Map.entry("Hungary|HUN", List.of("Budapest", "Debrecen", "Szeged", "Miskolc", "Pécs")),
            Map.entry("Romania|ROU", List.of("Bucharest", "Cluj-Napoca", "Timișoara", "Iași", "Constanța")),
            Map.entry("Bulgaria|BGR", List.of("Sofia", "Plovdiv", "Varna", "Burgas", "Ruse")),
            Map.entry("Croatia|HRV", List.of("Zagreb", "Split", "Rijeka", "Osijek", "Zadar")),
            Map.entry("Slovenia|SVN", List.of("Ljubljana", "Maribor", "Celje", "Kranj", "Koper")),
            Map.entry("Slovakia|SVK", List.of("Bratislava", "Košice", "Prešov", "Žilina", "Banská Bystrica")),
            Map.entry("Greece|GRC", List.of("Athens", "Thessaloniki", "Patras", "Heraklion", "Larissa")),
            Map.entry("Portugal|PRT", List.of("Lisbon", "Porto", "Braga", "Coimbra", "Funchal"))
        );

        for (Map.Entry<String, List<String>> entry : countryCities.entrySet()) {
            String[] parts = entry.getKey().split("\\|");
            String countryName = parts[0];
            String countryCode = parts[1];

            Country country = Country.builder()
                    .name(countryName)
                    .code(countryCode)
                    .build();
            country = countryRepository.save(country);

            for (String cityName : entry.getValue()) {
                City city = City.builder()
                        .name(cityName)
                        .country(country)
                        .build();
                cityRepository.save(city);
            }
        }

        log.info("Seeded {} countries with cities", countryCities.size());
    }

    private void seedFactoriesAndProducts() {
        long currentFactories = factoryRepository.count();
        long currentProducts = productRepository.count();

        if (currentFactories >= 100 && currentProducts >= 100) {
            log.info("Factories and products already seeded (factories={}, products={}), skipping", currentFactories, currentProducts);
            return;
        }

        List<City> allCities = cityRepository.findAll();
        if (allCities.isEmpty()) {
            log.warn("No cities available; skipping factory/product seeding");
            return;
        }

        List<Category> categories = ensureDefaultCategories();
        List<Factory> allFactories = new ArrayList<>(factoryRepository.findAll());
        Map<Long, Integer> factoryProductLoad = buildFactoryProductLoad(allFactories);

        int factoriesToCreate = Math.max(0, 100 - allFactories.size());
        for (int i = 0; i < factoriesToCreate; i++) {
            Factory factory = createFactory(allCities, allFactories.size() + 1);
            Factory savedFactory = factoryRepository.save(factory);
            allFactories.add(savedFactory);
            factoryProductLoad.put(savedFactory.getId(), 0);
        }

        int productsToCreate = Math.max(0, 100 - (int) productRepository.count());
        for (int i = 0; i < productsToCreate; i++) {
            Product product = createProduct(categories, allFactories, factoryProductLoad, (int) productRepository.count() + 1);
            productRepository.save(product);
        }

        log.info("Factory/Product seeding completed (factories={}, products={})", factoryRepository.count(), productRepository.count());
    }

    private Map<Long, Integer> buildFactoryProductLoad(List<Factory> factories) {
        Map<Long, Integer> load = factories.stream()
                .collect(Collectors.toMap(Factory::getId, factory -> 0));

        for (Object[] row : factoryRepository.findFactoryProductLinkCounts()) {
            Long factoryId = ((Number) row[0]).longValue();
            int productCount = ((Number) row[1]).intValue();
            load.put(factoryId, productCount);
        }

        return load;
    }

    private List<Category> ensureDefaultCategories() {
        List<String[]> defaults = List.of(
                new String[]{"Beverages", "Soft drinks, juices, and mineral water"},
                new String[]{"Dairy", "Milk, yogurt, cheese, and dairy products"},
                new String[]{"Bakery", "Bread, pastries, and baked goods"},
                new String[]{"Snacks", "Chips, nuts, and savory snacks"},
                new String[]{"Frozen", "Frozen meals, vegetables, and desserts"},
                new String[]{"Condiments", "Sauces, spices, oils, and dressings"}
        );

        for (String[] entry : defaults) {
            if (!categoryRepository.existsByName(entry[0])) {
                categoryRepository.save(Category.builder()
                        .name(entry[0])
                        .description(entry[1])
                        .build());
            }
        }

        return categoryRepository.findAll();
    }

    private Factory createFactory(List<City> cities, int sequence) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        City city = cities.get(random.nextInt(cities.size()));

        double baseLat = 44.0 + random.nextDouble(-3.5, 3.5);
        double baseLng = 20.0 + random.nextDouble(-8.0, 8.0);

        return Factory.builder()
                .name("Factory " + sequence)
                .address("Industrial Zone " + (100 + sequence) + ", " + city.getName())
                .country(city.getCountry())
                .city(city)
                .latitude(baseLat)
                .longitude(baseLng)
            .online(false)
                .build();
    }

    private Product createProduct(List<Category> categories,
                                  List<Factory> factories,
                                  Map<Long, Integer> factoryProductLoad,
                                  int sequence) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Category category = categories.get(random.nextInt(categories.size()));

        String productName;
        switch (category.getName()) {
            case "Beverages":
                productName = "Drink Blend " + sequence;
                break;
            case "Dairy":
                productName = "Dairy Select " + sequence;
                break;
            case "Bakery":
                productName = "Bakery Fresh " + sequence;
                break;
            case "Snacks":
                productName = "Snack Mix " + sequence;
                break;
            case "Frozen":
                productName = "Frozen Choice " + sequence;
                break;
            default:
                productName = "Condiment Plus " + sequence;
                break;
        }

        Set<Factory> linkedFactories = new HashSet<>();

        List<Factory> availableFactories = factories.stream()
                .filter(factory -> factoryProductLoad.getOrDefault(factory.getId(), 0) < 30)
                .collect(Collectors.toList());

        if (!availableFactories.isEmpty()) {
            int linkedFactoriesCount = Math.min(availableFactories.size(), random.nextInt(1, 4));
            Collections.shuffle(availableFactories);
            List<Factory> selectedFactories = availableFactories.subList(0, linkedFactoriesCount);

            for (Factory selectedFactory : selectedFactories) {
                linkedFactories.add(selectedFactory);
                factoryProductLoad.put(selectedFactory.getId(), factoryProductLoad.getOrDefault(selectedFactory.getId(), 0) + 1);
            }
        }

        BigDecimal price = BigDecimal.valueOf(random.nextDouble(0.99, 79.99)).setScale(2, RoundingMode.HALF_UP);
        double weight = Math.round(random.nextDouble(0.2, 8.0) * 100.0) / 100.0;

        return Product.builder()
                .name(productName)
                .description("Seeded sample product for category " + category.getName())
                .price(price)
                .weight(weight)
                .onSale(random.nextInt(100) < 35)
                .category(category)
                .factories(linkedFactories)
                .build();
    }
}
