package com.github.fmaiassistent.web.ui;

import com.github.fmaiassistent.domain.entity.ClubEntity;
import com.github.fmaiassistent.domain.entity.CompetitionEntity;
import com.github.fmaiassistent.domain.entity.PlayerEntity;
import com.github.fmaiassistent.service.*;
import com.github.fmaiassistent.domain.enums.MoneyCurrency;
import com.github.fmaiassistent.repository.*;
import com.github.fmaiassistent.player.AttributeDefinitions;
import com.github.fmaiassistent.player.FieldDef;
import com.github.fmaiassistent.service.DataIntegrityValidator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

@Route("")
@PageTitle("FM AI Assistent")
@CssImport(value = "./styles/player-grid.css", themeFor = "vaadin-grid")
public class MainView extends VerticalLayout {
    private static final Set<String> NUMERIC_SORT_COLUMNS = Set.of(
            "ID", "CLUB_ID", "PLAYING_CLUB_ID", "CURRENT_REPUTATION", "HOME_REPUTATION", "WORLD_REPUTATION",
            "CA", "PA", "ASKING_PRICE", "ASKING_PRICE_RAW", "SALARY_PA", "SALARY_WEEKLY_RAW", "AGE", "HEIGHT_CM",
            "REPUTATION", "TRANSFER_BUDGET", "PAYROLL_BUDGET",
            "GOALKEEPER", "DEFENDER_LEFT", "DEFENDER_CENTRAL", "DEFENDER_RIGHT", "WING_BACK_LEFT",
            "DEFENSIVE_MIDFIELDER", "WING_BACK_RIGHT", "MIDFIELDER_LEFT", "MIDFIELDER_CENTRAL",
            "MIDFIELDER_RIGHT", "ATTACKING_MIDFIELDER_LEFT", "ATTACKING_MIDFIELDER_CENTRAL",
            "ATTACKING_MIDFIELDER_RIGHT", "STRIKER",
            "CROSSING", "DRIBBLING", "FINISHING", "HEADING", "LONG_SHOTS", "MARKING", "OFF_THE_BALL",
            "PASSING", "PENALTIES", "TACKLING", "VISION", "HANDLING", "AERIAL_ABILITY", "COMMAND_OF_AREA",
            "COMMUNICATION", "KICKING", "THROWING", "ANTICIPATION", "DECISIONS", "ONE_ON_ONES",
            "POSITIONING", "REFLEXES", "FIRST_TOUCH", "TECHNIQUE", "LEFT_FOOT", "RIGHT_FOOT", "FLAIR",
            "CORNERS", "TEAMWORK", "WORK_RATE", "LONG_THROWS", "ECCENTRICITY", "RUSHING_OUT",
            "TENDENCY_TO_PUNCH", "ACCELERATION", "FREE_KICKS", "STRENGTH", "STAMINA", "PACE",
            "JUMPING_REACH", "LEADERSHIP", "DIRTINESS", "BALANCE", "BRAVERY", "CONSISTENCY",
            "AGGRESSION", "AGILITY", "IMPORTANT_MATCHES", "INJURY_PRONENESS", "VERSATILITY",
            "NATURAL_FITNESS", "DETERMINATION", "COMPOSURE", "CONCENTRATION");
    private static final Set<String> MONEY_COLUMNS = Set.of(
            "ASKING_PRICE", "ASKING_PRICE_RAW", "SALARY_PA", "SALARY_WEEKLY_RAW",
            "BALANCE", "TRANSFER_BUDGET", "PAYROLL_BUDGET");

    private final DatabaseLoadAllService loadAll;
    private final PlayerDatabaseService players;
    private final ClubDatabaseService clubs;
    private final CompetitionDatabaseService competitions;
    private final AppSettingsService settings;
    private final DataIntegrityValidator integrityValidator;

    private final Dialog loadingDialog = new Dialog();
    private final ProgressBar spinner = new ProgressBar();
    private final Button loadButton = new Button(Lang.get("header.loadFromRam"));
    private final Button settingsButton = new Button(Lang.get("header.settings"));
    private final Button filterButton = new Button(Lang.get("header.filter"));
    private final Span status = new Span();
    private final Tabs tabs = new Tabs();
    private final Div content = new Div();
    private final Grid<PlayerEntity> playersGrid = new Grid<>();
    private final Grid<ClubEntity> clubsGrid = new Grid<>();
    private final Grid<CompetitionEntity> competitionsGrid = new Grid<>();

    private final Tab playersTab = new Tab(Lang.get("tab.players"));
    private final Tab clubsTab = new Tab(Lang.get("tab.clubs"));
    private final Tab competitionsTab = new Tab(Lang.get("tab.competitions"));
    private PlayerFilterCriteria playerFilter = PlayerFilterCriteria.empty();
    private ClubFilterCriteria clubFilter = ClubFilterCriteria.empty();
    private CompetitionFilterCriteria competitionFilter = CompetitionFilterCriteria.empty();
    private MoneyCurrency currency;

    public MainView(
            DatabaseLoadAllService loadAll,
            PlayerDatabaseService players,
            ClubDatabaseService clubs,
            CompetitionDatabaseService competitions,
            AppSettingsService settings,
            DataIntegrityValidator integrityValidator) {
        this.loadAll = loadAll;
        this.players = players;
        this.clubs = clubs;
        this.competitions = competitions;
        this.settings = settings;
        this.integrityValidator = integrityValidator;
        this.currency = settings.currency();

        setSizeFull();
        setPadding(false);
        setSpacing(false);

        add(header(), tabs, content);
        configureTabs();
        configureGrid(playersGrid);
        configureGrid(clubsGrid);
        configureGrid(competitionsGrid);
        configureLoadingDialog();
        playersGrid.addItemClickListener(event -> openPlayerDetailsDialog(event.getItem()));
        updateStatus(null);
        showPlayers();
    }

    private HorizontalLayout header() {
        loadButton.addClickListener(event -> loadAllData());
        settingsButton.addClickListener(event -> openSettingsDialog());
        filterButton.addClickListener(event -> openFilterDialog());
        status.getStyle().set("font-size", "var(--lumo-font-size-s)");
        status.getStyle().set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout header = new HorizontalLayout(loadButton, settingsButton, filterButton, status);
        header.setWidthFull();
        header.setAlignItems(Alignment.CENTER);
        header.setPadding(true);
        header.setSpacing(true);
        header.getStyle().set("border-bottom", "1px solid var(--lumo-contrast-10pct)");
        return header;
    }

    private void configureTabs() {
        tabs.add(playersTab, clubsTab, competitionsTab);
        tabs.setWidthFull();
        tabs.addSelectedChangeListener(event -> {
            filterButton.setVisible(event.getSelectedTab() == playersTab
                    || event.getSelectedTab() == clubsTab
                    || event.getSelectedTab() == competitionsTab);
            if (event.getSelectedTab() == playersTab) {
                showPlayers();
            } else if (event.getSelectedTab() == clubsTab) {
                showClubs();
            } else {
                showCompetitions();
            }
        });
    }

    private void configureGrid(Grid<?> grid) {
        grid.setSizeFull();
        grid.setColumnReorderingAllowed(true);
        grid.getStyle().set("border", "0");
    }

    private void loadAllData() {
        UI ui = UI.getCurrent();
        loadButton.setEnabled(false);
        loadButton.setText(Lang.get("header.loading"));
        loadingDialog.open();
        
        CompletableFuture
                .supplyAsync(() -> {
                    try {
                        return loadAll.loadAll(
                                null,
                                DatabaseLoadAllService.LoadAllResult.defaultBuild(),
                                null
                        );
                    } catch (IOException ex) {
                        throw new CompletionException(ex);
                    }
                })
                .thenAccept(result -> ui.access(() -> {
                    updateStatus(result);
                    refreshSelectedTab();
                    checkDataIntegrity();
                    
                    Notification.show(
                            Lang.get("notify.loaded"),
                            3000,
                            Notification.Position.TOP_CENTER
                    );
                }))
                .exceptionally(ex -> {
                    ui.access(() -> {
                        Throwable cause = ex instanceof CompletionException && ex.getCause() != null
                                ? ex.getCause()
                                : ex;

                        Notification.show(
                                Lang.get("notify.loadFailed", cause.getMessage()),
                                8000,
                                Notification.Position.TOP_CENTER
                        );
                    });

                    return null;
                })
                .whenComplete((result, ex) -> ui.access(() -> {
                    loadingDialog.close();
                    loadButton.setEnabled(true);
                    loadButton.setText(Lang.get("header.loadFromRam"));
                }));
    }

    private void refreshSelectedTab() {
        if (tabs.getSelectedTab() == playersTab) {
            showPlayers();
        } else if (tabs.getSelectedTab() == clubsTab) {
            showClubs();
        } else {
            showCompetitions();
        }
    }

    private void showPlayers() {
        List<PlayerColumn> columns = List.of(
                new PlayerColumn("NAME", Lang.get("col.name"), PlayerEntity::getName),
                new PlayerColumn("AGE", Lang.get("col.age"), PlayerEntity::getAge),
                new PlayerColumn("HEIGHT_CM", Lang.get("col.height"), PlayerEntity::getHeightCm),
                new PlayerColumn("NATIONALITY", Lang.get("col.nationality"), PlayerEntity::getNationality),
                new PlayerColumn("CLUB", Lang.get("col.club"), PlayerEntity::getClub),
                new PlayerColumn("PLAYING_CLUB", Lang.get("col.playingClub"), PlayerEntity::getPlayingClub),
                new PlayerColumn("POSITION", Lang.get("col.position"), PositionTextFormatter::format),
                new PlayerColumn("CA", Lang.get("col.ca"), PlayerEntity::getCa),
                new PlayerColumn("PA", Lang.get("col.pa"), PlayerEntity::getPa),
                new PlayerColumn("SALARY_WEEKLY_RAW", Lang.get("col.salaryWeekly"), PlayerEntity::getSalaryWeeklyRaw),
                new PlayerColumn("ASKING_PRICE", Lang.get("col.askingPrice"), PlayerEntity::getAskingPrice),
                new PlayerColumn("CONTRACT_END_DATE", Lang.get("col.contractEnd"), PlayerEntity::getContractEndDate),
                new PlayerColumn("TRANSFER_LISTED", Lang.get("col.transferListed"), PlayerEntity::getTransferListed),
                new PlayerColumn("LISTED_FOR_LOAN", Lang.get("col.listedForLoan"), PlayerEntity::getListedForLoan),
                new PlayerColumn("TRANSFER_AGREED", Lang.get("col.transferAgreed"), PlayerEntity::getTransferAgreed),
                new PlayerColumn("FUTURE_TRANSFER_CLUB", Lang.get("col.futureTransferClub"), PlayerEntity::getFutureTransferClub),
                new PlayerColumn("FUTURE_TRANSFER_DATE", Lang.get("col.futureTransferDate"), PlayerEntity::getFutureTransferDate),
                new PlayerColumn("FUTURE_TRANSFER_CONTRACT_END_DATE", Lang.get("col.futureContractEnd"), PlayerEntity::getFutureTransferContractEndDate),
                new PlayerColumn("INJURED", Lang.get("col.injured"), PlayerEntity::getInjured),
                new PlayerColumn("INJURY", Lang.get("col.injury"), PlayerEntity::getInjury),
                new PlayerColumn("INJURY_LIGHT_TRAINING_DAYS_REMAINING", Lang.get("col.lightTrainingDays"), PlayerEntity::getInjuryLightTrainingDaysRemaining),
                new PlayerColumn("INJURY_FULL_TRAINING_DAYS_REMAINING", Lang.get("col.fullTrainingDays"), PlayerEntity::getInjuryFullTrainingDaysRemaining),
                new PlayerColumn("INJURY_EXPECTED_RETURN", Lang.get("col.expectedReturn"), PlayerEntity::getInjuryExpectedReturn),
                new PlayerColumn("CURRENT_REPUTATION", Lang.get("col.currentReputation"), PlayerEntity::getCurrentReputation),
                new PlayerColumn("HOME_REPUTATION", Lang.get("col.homeReputation"), PlayerEntity::getHomeReputation),
                new PlayerColumn("WORLD_REPUTATION", Lang.get("col.worldReputation"), PlayerEntity::getWorldReputation));
        List<PlayerEntity> rows = playerFilter.isEmpty() ? players.findAllPlayerEntities() : players.findPlayerEntities(playerFilter);
        setPlayerGrid(columns, rows);
        if (!playerFilter.isEmpty()) {
            status.setText(Lang.get("status.filteredPlayers", rows.size(), players.countPlayers()));
        }
    }

    private void showClubs() {
        List<GridColumn> columns = List.of(
                new GridColumn("NAME", Lang.get("col.nameClub")),
                new GridColumn("COMPETITION", Lang.get("col.competition")),
                new GridColumn("NATION", Lang.get("col.nation")),
                new GridColumn("REPUTATION", Lang.get("col.reputation")),
                new GridColumn("BALANCE", Lang.get("col.balance")),
                new GridColumn("TRANSFER_BUDGET", Lang.get("col.transferBudget")),
                new GridColumn("PAYROLL_BUDGET", Lang.get("col.payrollBudget")));
        List<ClubEntity> rows = clubs.findClubEntities(clubFilter);
        setClubGrid(columns, rows);
        if (!clubFilter.isEmpty()) {
            status.setText(Lang.get("status.filteredClubs", rows.size(), clubs.countClubs()));
        }
    }

    private void showCompetitions() {
        List<GridColumn> columns = List.of(
                new GridColumn("NAME", Lang.get("col.nameClub")),
                new GridColumn("NATION", Lang.get("col.nation")),
                new GridColumn("REPUTATION", Lang.get("col.reputation")),
                new GridColumn("GENDER", Lang.get("col.gender")));
        List<CompetitionEntity> rows = competitions.findCompetitionEntities(competitionFilter);
        setCompetitionGrid(columns, rows);
        if (!competitionFilter.isEmpty()) {
            status.setText(Lang.get("status.filteredCompetitions", rows.size(), competitions.countCompetitions()));
        }
    }

    private void setClubGrid(List<GridColumn> columns, List<ClubEntity> rows) {
        clubsGrid.removeAllColumns();
        for (GridColumn column : columns) {
            clubsGrid.addColumn(club -> displayColumn(column.key(), clubColumnValue(club, column.key())))
                    .setKey(column.key())
                    .setHeader(column.header())
                    .setAutoWidth(true)
                    .setResizable(true)
                    .setComparator((left, right) -> compareClubColumn(left, right, column.key()))
                    .setSortable(true);
        }
        clubsGrid.setItems(rows);
        content.removeAll();
        content.setSizeFull();
        content.add(clubsGrid);
        content.getStyle().set("height", "calc(100vh - 120px)");
    }

    private void setCompetitionGrid(List<GridColumn> columns, List<CompetitionEntity> rows) {
        competitionsGrid.removeAllColumns();
        for (GridColumn column : columns) {
            competitionsGrid.addColumn(competition -> displayColumn(column.key(), competitionColumnValue(competition, column.key())))
                    .setKey(column.key())
                    .setHeader(column.header())
                    .setAutoWidth(true)
                    .setResizable(true)
                    .setComparator((left, right) -> compareCompetitionColumn(left, right, column.key()))
                    .setSortable(true);
        }
        competitionsGrid.setItems(rows);
        content.removeAll();
        content.setSizeFull();
        content.add(competitionsGrid);
        content.getStyle().set("height", "calc(100vh - 120px)");
    }

    private void setPlayerGrid(List<PlayerColumn> columns, List<PlayerEntity> rows) {
        playersGrid.removeAllColumns();
        playersGrid.setPartNameGenerator(this::playerRowPartName);
        for (PlayerColumn column : columns) {
            playersGrid.addColumn(player -> displayColumn(column.key(), column.value(player)))
                    .setKey(column.key())
                    .setHeader(column.header())
                    .setAutoWidth(true)
                    .setResizable(true)
                    .setComparator((left, right) -> comparePlayerColumn(left, right, column))
                    .setSortable(true);
        }
        playersGrid.setItems(rows);
        content.removeAll();
        content.setSizeFull();
        content.add(playersGrid);
        content.getStyle().set("height", "calc(100vh - 120px)");
    }

    private String playerRowPartName(PlayerEntity player) {
        String filterClub = playerFilter.club();
        if (filterClub == null || filterClub.isBlank()) {
            return null;
        }
        boolean contractedToFilter = sameText(player.getClub(), filterClub);
        boolean playingAtFilter = sameText(player.getPlayingClub(), filterClub);
        if (contractedToFilter && !playingAtFilter) {
            return "contract-club-loaned-out";
        }
        if (playingAtFilter && !contractedToFilter) {
            return "playing-club-loaned-in";
        }
        return null;
    }

    private void configureLoadingDialog() {
        spinner.setIndeterminate(true);
        loadingDialog.setModality(ModalityMode.STRICT);
        loadingDialog.setCloseOnEsc(false);
        loadingDialog.setCloseOnOutsideClick(false);
        loadingDialog.setDraggable(false);
        loadingDialog.setResizable(false);

        VerticalLayout content = new VerticalLayout(
                spinner,
                new Span(Lang.get("header.loading"))
        );
        content.setAlignItems(FlexComponent.Alignment.CENTER);
        content.setPadding(true);
        
        loadingDialog.add(content);
    }

    private void openPlayerDetailsDialog(PlayerEntity player) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(display(player.getName()));
        dialog.setWidth("980px");
        dialog.setMaxWidth("calc(100vw - 32px)");

        VerticalLayout info = new VerticalLayout(detailLayout(List.of(
                new DetailField(Lang.get("detail.name"), player.getName()),
                new DetailField(Lang.get("detail.age"), player.getAge()),
                new DetailField(Lang.get("detail.height"), heightDisplay(player)),
                new DetailField(Lang.get("detail.nationality"), player.getNationality()),
                new DetailField(Lang.get("detail.club"), player.getClub()),
                new DetailField(Lang.get("detail.playingClub"), player.getPlayingClub()),
                new DetailField(Lang.get("detail.position"), PositionTextFormatter.format(player)),
                new DetailField(Lang.get("detail.salaryWeekly"), salaryWeeklyDisplay(player.getSalaryWeeklyRaw())),
                new DetailField(Lang.get("detail.askingPrice"), moneyDisplay(player.getAskingPrice())),
                new DetailField(Lang.get("detail.joinedClubDate"), player.getJoinedClubDate()),
                new DetailField(Lang.get("detail.contractEndDate"), player.getContractEndDate()),
                new DetailField(Lang.get("detail.currentReputation"), player.getCurrentReputation()),
                new DetailField(Lang.get("detail.homeReputation"), player.getHomeReputation()),
                new DetailField(Lang.get("detail.worldReputation"), player.getWorldReputation()))));
        info.setPadding(false);

        Checkbox showGoalkeeping = new Checkbox(Lang.get("detail.showGoalkeeping"));
        showGoalkeeping.setValue(isGoalkeeper(player));
        ComboBox<String> inPossessionRole = roleComboBox(Lang.get("detail.inPossessionRole"), PlayerRoleAttributeCatalog.IN_POSSESSION);
        ComboBox<String> outOfPossessionRole = roleComboBox(Lang.get("detail.outOfPossessionRole"), PlayerRoleAttributeCatalog.OUT_OF_POSSESSION);
        Div attributes = new Div();
        attributes.setWidthFull();
        renderAttributeColumns(attributes, player, showGoalkeeping.getValue(), Map.of());
        showGoalkeeping.addValueChangeListener(event -> renderAttributeColumns(
                attributes,
                player,
                event.getValue(),
                selectedRolePriorities(inPossessionRole, outOfPossessionRole)));
        inPossessionRole.addValueChangeListener(event -> {
            if (event.getValue() != null && !event.getValue().isBlank()) {
                outOfPossessionRole.clear();
            }
            renderAttributeColumns(attributes, player, showGoalkeeping.getValue(), selectedRolePriorities(inPossessionRole, outOfPossessionRole));
        });
        outOfPossessionRole.addValueChangeListener(event -> {
            if (event.getValue() != null && !event.getValue().isBlank()) {
                inPossessionRole.clear();
            }
            renderAttributeColumns(attributes, player, showGoalkeeping.getValue(), selectedRolePriorities(inPossessionRole, outOfPossessionRole));
        });
        HorizontalLayout attributeToolbar = new HorizontalLayout(showGoalkeeping, inPossessionRole, outOfPossessionRole);
        attributeToolbar.setWidthFull();
        attributeToolbar.setAlignItems(Alignment.END);
        attributeToolbar.expand(showGoalkeeping);
        VerticalLayout attributesView = new VerticalLayout(attributeToolbar, attributes);
        attributesView.setPadding(false);
        attributesView.setSpacing(true);

        Div positions = positionField(player);

        Tab infoTab = new Tab(Lang.get("detail.info"));
        Tab attributesTab = new Tab(Lang.get("detail.attributes"));
        Tab positionsTab = new Tab(Lang.get("detail.positions"));
        Tabs detailTabs = new Tabs(infoTab, attributesTab, positionsTab);
        Div detailContent = new Div(info);
        detailContent.setWidthFull();
        detailContent.getStyle().set("max-height", "70vh").set("overflow", "auto");
        detailTabs.addSelectedChangeListener(event -> {
            detailContent.removeAll();
            if (event.getSelectedTab() == infoTab) {
                detailContent.add(info);
            } else if (event.getSelectedTab() == attributesTab) {
                detailContent.add(attributesView);
            } else {
                detailContent.add(positions);
            }
        });

        Button close = new Button(Lang.get("detail.close"), event -> dialog.close());
        close.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(detailTabs, detailContent);
        dialog.getFooter().add(close);
        dialog.open();
    }

    private void openFilterDialog() {
        if (tabs.getSelectedTab() == clubsTab) {
            openClubFilterDialog();
        } else if (tabs.getSelectedTab() == competitionsTab) {
            openCompetitionFilterDialog();
        } else {
            openPlayerFilterDialog();
        }
    }

    private void openSettingsDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(Lang.get("settings.title"));
        dialog.setWidth("420px");
        dialog.setMaxWidth("calc(100vw - 32px)");
        
        Select<MoneyCurrency> currencySelect = new Select<>();
        currencySelect.setLabel(Lang.get("settings.currency"));
        currencySelect.setItems(MoneyCurrency.POUND, MoneyCurrency.DOLLAR, MoneyCurrency.EURO);
        currencySelect.setItemLabelGenerator(m -> trCurrencyLabel(m));
        currencySelect.setValue(currency);
        
        Select<String> langSelect = new Select<>();
        langSelect.setLabel(Lang.get("settings.language"));
        langSelect.setItems("English", "中文");
        langSelect.setValue(Lang.isChinese() ? "中文" : "English");
        
        Span file = new Span(Lang.get("settings.storedIn") + " " + settings.settingsPath());
        file.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("overflow-wrap", "anywhere");
        
        VerticalLayout layout = new VerticalLayout(currencySelect, langSelect, file);
        layout.setPadding(false);
        layout.setSpacing(true);
        dialog.add(layout);
        
        Button save = new Button(Lang.get("settings.save"), event -> {
            currency = currencySelect.getValue() == null ? MoneyCurrency.POUND : currencySelect.getValue();
            settings.saveCurrency(currency);
            String lang = langSelect.getValue();
            if ("中文".equals(lang)) {
                Lang.setLocale(java.util.Locale.CHINESE);
            } else {
                Lang.setLocale(java.util.Locale.ENGLISH);
            }
            refreshSelectedTab();
            Notification.show(Lang.get("notify.settingsSaved"), 2500, Notification.Position.TOP_CENTER);
            dialog.close();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button(Lang.get("settings.cancel"), event -> dialog.close());
        dialog.getFooter().add(cancel, save);
        dialog.open();
    }

    private void openPlayerFilterDialog() {
        
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(Lang.get("filter.playerTitle"));
        dialog.setWidth("1280px");
        dialog.setMaxWidth("calc(100vw - 32px)");

        TextField name = new TextField(Lang.get("filter.nameContains"));
        name.setValue(nullSafeValue(playerFilter.name()));
        Select<String> gender = new Select<>();
        gender.setLabel(Lang.get("filter.gender"));
        gender.setItems("", "male", "female");
        gender.setItemLabelGenerator(value -> value == null || value.isBlank() ? Lang.get("filter.genderAny") : value);
        gender.setValue(nullSafeValue(playerFilter.gender()));
        ComboBox<String> playingNation = comboBox(Lang.get("filter.playingNation"), players.findPlayingNations(), playerFilter.playingNation());
        ComboBox<String> playingCompetition = comboBox(Lang.get("filter.playingCompetition"), players.findPlayingCompetitions(), playerFilter.playingCompetition());
        ComboBox<String> club = comboBox(Lang.get("filter.clubFilter"), players.findClubs(), playerFilter.club());
        ComboBox<String> nationality = comboBox(Lang.get("filter.nationality"), competitions.findNations(), playerFilter.nationality());
        nationality.setValue(nullSafeValue(playerFilter.nationality()));
        
        IntegerField ageMin = intField(Lang.get("filter.ageMin"), playerFilter.ageMin(), 1, 80);
        IntegerField ageMax = intField(Lang.get("filter.ageMax"), playerFilter.ageMax(), 1, 80);
        IntegerField heightMin = intField(Lang.get("filter.heightMin"), playerFilter.heightMin(), 100, 230);
        IntegerField heightMax = intField(Lang.get("filter.heightMax"), playerFilter.heightMax(), 100, 230);
        IntegerField currentRepMin = intField(Lang.get("filter.currentRepMin"), defaultInt(playerFilter.currentReputationMin(), 1), 1, 10000);
        IntegerField currentRepMax = intField(Lang.get("filter.currentRepMax"), playerFilter.currentReputationMax(), 1, 10000);
        IntegerField homeRepMin = intField(Lang.get("filter.homeRepMin"), defaultInt(playerFilter.homeReputationMin(), 1), 1, 10000);
        IntegerField homeRepMax = intField(Lang.get("filter.homeRepMax"), playerFilter.homeReputationMax(), 1, 10000);
        IntegerField worldRepMin = intField(Lang.get("filter.worldRepMin"), defaultInt(playerFilter.worldReputationMin(), 1), 1, 10000);
        IntegerField worldRepMax = intField(Lang.get("filter.worldRepMax"), playerFilter.worldReputationMax(), 1, 10000);
        IntegerField caMin = intField(Lang.get("filter.caMin"), defaultInt(playerFilter.caMin(), 1), 1, 200);
        IntegerField caMax = intField(Lang.get("filter.caMax"), playerFilter.caMax(), 1, 200);
        IntegerField paMin = intField(Lang.get("filter.paMin"), defaultInt(playerFilter.paMin(), 1), 1, 200);
        IntegerField paMax = intField(Lang.get("filter.paMax"), playerFilter.paMax(), 1, 200);
        LongField askingMin = new LongField(Lang.get("filter.askingPriceMin"), playerFilter.askingPriceMin());
        LongField askingMax = new LongField(Lang.get("filter.askingPriceMax"), playerFilter.askingPriceMax());
        LongField salaryMax = new LongField(Lang.get("filter.salaryMax"), playerFilter.salaryMax());
        DatePicker contractFrom = new DatePicker(Lang.get("filter.contractEndFrom"));
        contractFrom.setValue(playerFilter.contractEndDateFrom());
        DatePicker contractTo = new DatePicker(Lang.get("filter.contractEndTo"));
        contractTo.setValue(playerFilter.contractEndDateTo());

        FormLayout basicFilters = new FormLayout(
                name, gender,
                playingNation, playingCompetition,
                ageMin, ageMax,
                heightMin, heightMax,
                club, salaryMax.field(),
                askingMin.field(), askingMax.field(),
                contractFrom, contractTo,
                caMin, caMax,
                paMin, paMax,
                currentRepMin, currentRepMax,
                homeRepMin, homeRepMax,
                worldRepMin, worldRepMax,
                nationality
                );
        basicFilters.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("720px", 2));

        Map<String, PositionLevel> selectedPositions = new LinkedHashMap<>();
        for (FieldDef field : AttributeDefinitions.POSITION_FIELDS) {
            String column = PlayerColumnNames.toColumnName(field.name()).toUpperCase();
            PositionLevel initial = PositionLevel.fromMinimum(playerFilter.positionMinimums().get(column));
            selectedPositions.put(column, initial);
        }

        VerticalLayout playerTab = new VerticalLayout(basicFilters);
        playerTab.setPadding(false);
        playerTab.setSpacing(true);

        Div positionFilterLayout = positionFilterField(selectedPositions);

        Map<String, IntegerField> attributeFields = new LinkedHashMap<>();
        Div attributeLayout = new Div();
        attributeLayout.setWidthFull();
        attributeLayout.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(6, minmax(180px, 1fr))")
                .set("gap", "16px")
                .set("align-items", "start");

        Tab filtersTab = new Tab(Lang.get("filter.filters"));
        Tab positionsTab = new Tab(Lang.get("filter.positions"));
        Tab attributesTab = new Tab(Lang.get("filter.attributes"));
        Tabs dialogTabs = new Tabs(filtersTab, positionsTab, attributesTab);
        Div dialogContent = new Div(playerTab);
        dialogContent.setWidthFull();
        dialogContent.getStyle().set("max-height", "70vh").set("overflow", "auto");
        dialogTabs.addSelectedChangeListener(event -> {
            dialogContent.removeAll();
            if (event.getSelectedTab() == filtersTab) {
                dialogContent.add(playerTab);
            } else if (event.getSelectedTab() == positionsTab) {
                dialogContent.add(positionFilterLayout);
            } else {
                createAttributeFields(attributeFields, attributeLayout);
                dialogContent.add(attributeLayout);
            }
        });

        Button apply = new Button(Lang.get("filter.apply"), event -> {
            createAttributeFields(attributeFields, attributeLayout);
            if (!validPlayerFilter(
                    currentRepMin, currentRepMax,
                    homeRepMin, homeRepMax,
                    worldRepMin, worldRepMax,
                    caMin, caMax,
                    paMin, paMax,
                    heightMin, heightMax,
                    attributeFields)) {
                return;
            }
            playerFilter = new PlayerFilterCriteria(
                    name.getValue(),
                    gender.getValue(),
                    playingNation.getValue(),
                    playingCompetition.getValue(),
                    club.getValue(),
                    ageMin.getValue(), ageMax.getValue(),
                    heightMin.getValue(), heightMax.getValue(),
                    nationality.getValue(),
                    defaultInt(currentRepMin.getValue(), 1), currentRepMax.getValue(),
                    defaultInt(homeRepMin.getValue(), 1), homeRepMax.getValue(),
                    defaultInt(worldRepMin.getValue(), 1), worldRepMax.getValue(),
                    defaultInt(caMin.getValue(), 1), caMax.getValue(),
                    defaultInt(paMin.getValue(), 1), paMax.getValue(),
                    contractFrom.getValue(), contractTo.getValue(),
                    askingMin.value(), askingMax.value(),
                    salaryMax.value(),
                    selectedPositionMinimums(selectedPositions),
                    selectedAttributeMinimums(attributeFields));
            showPlayers();
            dialog.close();
        });
        apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        
        Button clear = new Button(Lang.get("filter.clear"), event -> {
            playerFilter = PlayerFilterCriteria.empty();
            showPlayers();
            updateStatus(null);
            dialog.close();
        });
        Button cancel = new Button(Lang.get("filter.cancel"), event -> dialog.close());

        dialog.add(dialogTabs, dialogContent);
        dialog.getFooter().add(clear, cancel, apply);
        dialog.open();
    }

    private void openClubFilterDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(Lang.get("filter.clubTitle"));
        dialog.setWidth("1280px");
        dialog.setMaxWidth("calc(100vw - 32px)");
        
        List<ClubEntity> clubRows = clubs.findAllClubs();
        ComboBox<String> name = comboBox(Lang.get("col.nameClub"), distinctColumnValues(clubRows, "NAME"), clubFilter.name());
        ComboBox<String> competition = comboBox(Lang.get("col.competition"), distinctColumnValues(clubRows, "COMPETITION"), clubFilter.competition());
        ComboBox<String> nation = comboBox(Lang.get("col.nation"), distinctColumnValues(clubRows, "NATION"), clubFilter.nation());
        
        IntegerField reputationMin = intField(Lang.get("filter.reputationMin"), clubFilter.reputationMin(), 1, 10000);
        IntegerField reputationMax = intField(Lang.get("filter.reputationMax"), clubFilter.reputationMax(), 1, 10000);
        LongField balanceMin = new LongField(Lang.get("filter.balanceMin"), clubFilter.balanceMin());
        LongField balanceMax = new LongField(Lang.get("filter.balanceMax"), clubFilter.balanceMax());
        LongField transferMin = new LongField(Lang.get("filter.transferBudgetMin"), clubFilter.transferBudgetMin());
        LongField transferMax = new LongField(Lang.get("filter.transferBudgetMax"), clubFilter.transferBudgetMax());
        LongField payrollMin = new LongField(Lang.get("filter.payrollMin"), clubFilter.payrollBudgetMin());
        LongField payrollMax = new LongField(Lang.get("filter.payrollMax"), clubFilter.payrollBudgetMax());

        FormLayout filters = new FormLayout(
                name, competition,
                nation,
                reputationMin, reputationMax,
                balanceMin.field(), balanceMax.field(),
                transferMin.field(), transferMax.field(),
                payrollMin.field(), payrollMax.field());
        filters.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("720px", 2));

        Div dialogContent = new Div(filters);
        dialogContent.setWidthFull();
        dialogContent.getStyle().set("max-height", "70vh").set("overflow", "auto");

        Button apply = new Button(Lang.get("filter.apply"), event -> {
            if (!validIntegerField(reputationMin, 1, 10000)
                    || !validIntegerField(reputationMax, 1, 10000)
                    || !validRange(Lang.get("col.reputation"), reputationMin.getValue(), reputationMax.getValue())
                    || !validRange(Lang.get("col.balance"), balanceMin.value(), balanceMax.value())
                    || !validRange(Lang.get("col.transferBudget"), transferMin.value(), transferMax.value())
                    || !validRange(Lang.get("col.payrollBudget"), payrollMin.value(), payrollMax.value())) {
                return;
            }
            clubFilter = new ClubFilterCriteria(
                    name.getValue(),
                    competition.getValue(),
                    nation.getValue(),
                    reputationMin.getValue(), reputationMax.getValue(),
                    balanceMin.value(), balanceMax.value(),
                    transferMin.value(), transferMax.value(),
                    payrollMin.value(), payrollMax.value());
            showClubs();
            dialog.close();
        });
        apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        
        Button clear = new Button(Lang.get("filter.clear"), event -> {
            clubFilter = ClubFilterCriteria.empty();
            showClubs();
            updateStatus(null);
            dialog.close();
        });
        Button cancel = new Button(Lang.get("filter.cancel"), event -> dialog.close());

        dialog.add(dialogContent);
        dialog.getFooter().add(clear, cancel, apply);
        dialog.open();
    }

    private void openCompetitionFilterDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(Lang.get("filter.competitionTitle"));
        dialog.setWidth("1280px");
        dialog.setMaxWidth("calc(100vw - 32px)");
        
        ComboBox<String> name = comboBox(Lang.get("col.nameClub"), competitions.findNames(), competitionFilter.name());
        ComboBox<String> nation = comboBox(Lang.get("col.nation"), competitions.findNations(), competitionFilter.nation());
        ComboBox<String> gender = comboBox(Lang.get("col.gender"), competitions.findGenders(), competitionFilter.gender());
        IntegerField reputationMin = intField(Lang.get("filter.reputationMin"), competitionFilter.reputationMin(), 1, 10000);
        IntegerField reputationMax = intField(Lang.get("filter.reputationMax"), competitionFilter.reputationMax(), 1, 10000);

        FormLayout filters = new FormLayout(
                name, nation,
                reputationMin, reputationMax,
                gender);
        filters.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("720px", 2));

        Div dialogContent = new Div(filters);
        dialogContent.setWidthFull();
        dialogContent.getStyle().set("max-height", "70vh").set("overflow", "auto");

        Button apply = new Button(Lang.get("filter.apply"), event -> {
            if (!validIntegerField(reputationMin, 1, 10000)
                    || !validIntegerField(reputationMax, 1, 10000)
                    || !validRange(Lang.get("col.reputation"), reputationMin.getValue(), reputationMax.getValue())) {
                return;
            }
            competitionFilter = new CompetitionFilterCriteria(
                    name.getValue(),
                    nation.getValue(),
                    reputationMin.getValue(),
                    reputationMax.getValue(),
                    gender.getValue());
            showCompetitions();
            dialog.close();
        });
        apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        
        Button clear = new Button(Lang.get("filter.clear"), event -> {
            competitionFilter = CompetitionFilterCriteria.empty();
            showCompetitions();
            updateStatus(null);
            dialog.close();
        });
        Button cancel = new Button(Lang.get("filter.cancel"), event -> dialog.close());

        dialog.add(dialogContent);
        dialog.getFooter().add(clear, cancel, apply);
        dialog.open();
    }

    private void updateStatus(DatabaseLoadAllService.LoadAllResult result) {
        if (result == null) {
            status.setText(Lang.get("status.players", players.countPlayers())
                    + " | " + Lang.get("status.clubs", clubs.countClubs())
                    + " | " + Lang.get("status.competitions", competitions.countCompetitions()));
            return;
        }
        status.setText(Lang.get("status.pid", result.pid())
                + " | " + Lang.get("status.gameDate", nullSafe(result.gameDate()))
                + " | " + Lang.get("status.players", result.players())
                + " | " + Lang.get("status.clubs", result.clubs())
                + " | " + Lang.get("status.competitions", result.competitions()));
    }

    private static String display(Object value) {
        return value == null ? "" : Objects.toString(value);
    }

    private String displayColumn(String column, Object value) {
        if ("SALARY_WEEKLY_RAW".equals(column)) {
            return salaryWeeklyDisplay(value);
        }
        return MONEY_COLUMNS.contains(column) ? moneyDisplay(value) : display(value);
    }

    private String salaryWeeklyDisplay(Object value) {
        Long pounds = sortableLong(value);
        if (pounds == null) {
            return "";
        }
        MoneyCurrency selected = currency == null ? MoneyCurrency.POUND : currency;
        long roundedPounds = roundDisplayedWeeklySalary(pounds);
        long converted = convertPounds(roundedPounds, selected);
        if (selected != MoneyCurrency.POUND) {
            converted = roundDisplayedWeeklySalaryCurrency(converted);
        }
        return selected.symbol() + NumberFormat.getIntegerInstance(Locale.US).format(converted);
    }

    private String moneyDisplay(Object value) {
        Long pounds = sortableLong(value);
        if (pounds == null) {
            return "";
        }
        MoneyCurrency selected = currency == null ? MoneyCurrency.POUND : currency;
        long converted = convertPounds(pounds, selected);
        if (selected != MoneyCurrency.POUND) {
            converted = roundDisplayedCurrencyAmount(converted);
        }
        return selected.symbol() + NumberFormat.getIntegerInstance(Locale.US).format(converted);
    }

    private static long convertPounds(long pounds, MoneyCurrency selected) {
        return BigDecimal.valueOf(pounds)
                .multiply(selected.rateFromPounds())
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
    }

    private static String heightDisplay(PlayerEntity player) {
        Integer cm = player.getHeightCm();
        if (cm == null || cm <= 0) {
            return "";
        }
        int totalInches = (int) Math.round(cm / 2.54);
        return cm + " cm (" + (totalInches / 12) + "'" + (totalInches % 12) + "\")";
    }

    private static FormLayout detailLayout(List<DetailField> fields) {
        FormLayout layout = new FormLayout();
        layout.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("720px", 2));
        fields.stream()
                .map(field -> detailField(field.label(), field.value()))
                .forEach(layout::add);
        return layout;
    }

    private static Div detailField(String label, Object value) {
        Span labelText = new Span(label);
        labelText.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("color", "var(--lumo-secondary-text-color)");
        Span valueText = new Span(display(value));
        valueText.getStyle()
                .set("font-weight", "600")
                .set("line-height", "1.2");
        Div field = new Div(labelText, valueText);
        field.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "2px")
                .set("padding", "6px 0");
        return field;
    }

    private static Div positionField(PlayerEntity player) {
        Div field = new Div();
        field.getStyle()
                .set("position", "relative")
                .set("display", "grid")
                .set("grid-template-rows", "repeat(6, 1fr)")
                .set("gap", "6px")
                .set("width", "min(320px, 100%)")
                .set("aspect-ratio", "2 / 3")
                .set("margin", "0 auto")
                .set("padding", "10px")
                .set("box-sizing", "border-box")
                .set("border", "2px solid #d1fae5")
                .set("border-radius", "8px")
                .set("background", "linear-gradient(90deg, #064e3b 0%, #065f46 50%, #064e3b 100%)")
                .set("overflow", "hidden");

        addFieldLine(field, "50%", "0", "100%", "2px", "#d1fae580", "translateY(-1px)");
        addFieldLine(field, "50%", "50%", "68px", "68px", "#d1fae580", "translate(-50%, -50%)");
        addPenaltyBox(field, "top");
        addPenaltyBox(field, "bottom");

        field.add(
                positionFieldRow(positionRow(null, pos(player, "ST", "Striker"), null)),
                positionFieldRow(List.of(pos(player, "AML", "AttackingMidfielderLeft"), pos(player, "AMC", "AttackingMidfielderCentral"), pos(player, "AMR", "AttackingMidfielderRight"))),
                positionFieldRow(List.of(pos(player, "ML", "MidfielderLeft"), pos(player, "MC", "MidfielderCentral"), pos(player, "MR", "MidfielderRight"))),
                positionFieldRow(List.of(pos(player, "WBL", "WingBackLeft"), pos(player, "DMC", "DefensiveMidfielder"), pos(player, "WBR", "WingBackRight"))),
                positionFieldRow(List.of(pos(player, "DL", "DefenderLeft"), pos(player, "DC", "DefenderCentral"), pos(player, "DR", "DefenderRight"))),
                positionFieldRow(positionRow(null, pos(player, "GK", "Goalkeeper"), null))
        );
        return field;
    }

    private static Div positionFilterField(Map<String, PositionLevel> selectedPositions) {
        Div field = emptyField();
        field.add(
                positionFilterRow(blank(), positionFilterTile("ST", "Striker", "STRIKER", selectedPositions), blank()),
                positionFilterRow(
                        positionFilterTile("AML", "Attacking Midfielder Left", "ATTACKING_MIDFIELDER_LEFT", selectedPositions),
                        positionFilterTile("AMC", "Attacking Midfielder Central", "ATTACKING_MIDFIELDER_CENTRAL", selectedPositions),
                        positionFilterTile("AMR", "Attacking Midfielder Right", "ATTACKING_MIDFIELDER_RIGHT", selectedPositions)),
                positionFilterRow(
                        positionFilterTile("ML", "Midfielder Left", "MIDFIELDER_LEFT", selectedPositions),
                        positionFilterTile("MC", "Midfielder Central", "MIDFIELDER_CENTRAL", selectedPositions),
                        positionFilterTile("MR", "Midfielder Right", "MIDFIELDER_RIGHT", selectedPositions)),
                positionFilterRow(
                        positionFilterTile("WBL", "Wing Back Left", "WING_BACK_LEFT", selectedPositions),
                        positionFilterTile("DMC", "Defensive Midfielder", "DEFENSIVE_MIDFIELDER", selectedPositions),
                        positionFilterTile("WBR", "Wing Back Right", "WING_BACK_RIGHT", selectedPositions)),
                positionFilterRow(
                        positionFilterTile("DL", "Defender Left", "DEFENDER_LEFT", selectedPositions),
                        positionFilterTile("DC", "Defender Central", "DEFENDER_CENTRAL", selectedPositions),
                        positionFilterTile("DR", "Defender Right", "DEFENDER_RIGHT", selectedPositions)),
                positionFilterRow(blank(), positionFilterTile("GK", "Goalkeeper", "GOALKEEPER", selectedPositions), blank())
        );
        return field;
    }

    private static Div emptyField() {
        Div field = new Div();
        field.getStyle()
                .set("position", "relative")
                .set("display", "grid")
                .set("grid-template-rows", "repeat(6, 1fr)")
                .set("gap", "7px")
                .set("width", "min(360px, 100%)")
                .set("aspect-ratio", "2 / 3")
                .set("margin", "0 auto")
                .set("padding", "12px")
                .set("box-sizing", "border-box")
                .set("border", "2px solid #d1fae5")
                .set("border-radius", "8px")
                .set("background", "linear-gradient(90deg, #064e3b 0%, #065f46 50%, #064e3b 100%)")
                .set("overflow", "hidden");
        addFieldLine(field, "50%", "0", "100%", "2px", "#d1fae580", "translateY(-1px)");
        addFieldLine(field, "50%", "50%", "76px", "76px", "#d1fae580", "translate(-50%, -50%)");
        addPenaltyBox(field, "top");
        addPenaltyBox(field, "bottom");
        return field;
    }

    private static List<PositionTile> positionRow(PositionTile left, PositionTile center, PositionTile right) {
        List<PositionTile> row = new ArrayList<>();
        row.add(left);
        row.add(center);
        row.add(right);
        return row;
    }

    private static PositionTile pos(PlayerEntity player, String label, String fieldName) {
        String column = PlayerColumnNames.toColumnName(fieldName).toUpperCase();
        return new PositionTile(label, displayName(fieldName), player.getColumnValue(column));
    }

    private static Div positionFieldRow(List<PositionTile> positions) {
        Div row = new Div();
        row.getStyle()
                .set("position", "relative")
                .set("z-index", "1")
                .set("display", "grid")
                .set("grid-template-columns", "repeat(3, minmax(0, 1fr))")
                .set("gap", "6px")
                .set("align-items", "center");
        positions.forEach(position -> row.add(position == null ? new Div() : positionFieldTile(position)));
        return row;
    }

    private static Div positionFilterRow(Component... positions) {
        Div row = new Div();
        row.getStyle()
                .set("position", "relative")
                .set("z-index", "1")
                .set("display", "grid")
                .set("grid-template-columns", "repeat(3, minmax(0, 1fr))")
                .set("gap", "7px")
                .set("align-items", "center");
        row.add(positions);
        return row;
    }

    private static Div blank() {
        return new Div();
    }

    private static Button positionFilterTile(
            String shortName,
            String fullName,
            String column,
            Map<String, PositionLevel> selectedPositions) {
        PositionLevel initial = selectedPositions.getOrDefault(column, PositionLevel.CANNOT);
        Button button = new Button(filterPositionLabel(shortName, initial));
        button.getElement().setProperty("title", fullName);
        button.setWidthFull();
        button.getStyle()
                .set("min-width", "0")
                .set("min-height", "38px")
                .set("padding", "6px 4px")
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("font-weight", "800")
                .set("line-height", "1.1")
                .set("white-space", "normal");
        applyPositionColor(button, initial);
        button.addClickListener(event -> {
            PositionLevel next = selectedPositions.getOrDefault(column, PositionLevel.CANNOT).next();
            selectedPositions.put(column, next);
            button.setText(filterPositionLabel(shortName, next));
            applyPositionColor(button, next);
        });
        return button;
    }

    private static Div positionFieldTile(PositionTile position) {
        Span label = new Span(position.shortName());
        label.getStyle().set("font-weight", "800").set("line-height", "1");
        Span value = new Span(display(position.value()) + " - " + PositionTextFormatter.positionLevelText(position.value()));
        value.getStyle()
                .set("font-size", "var(--lumo-font-size-xs)")
                .set("line-height", "1.15")
                .set("text-align", "center");
        Div tile = new Div(label, value);
        PositionLevel level = PositionLevel.fromScore(position.value());
        tile.getElement().setProperty("title", position.fullName());
        tile.getStyle()
                .set("min-width", "0")
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("align-items", "center")
                .set("justify-content", "center")
                .set("gap", "3px")
                .set("padding", "5px 4px")
                .set("min-height", "42px")
                .set("border-radius", "8px")
                .set("background", level.color)
                .set("color", level.textColor)
                .set("border", "1px solid rgba(255,255,255,.55)")
                .set("box-shadow", "0 1px 3px rgba(0,0,0,.22)");
        return tile;
    }

    private static void addFieldLine(Div field, String top, String left, String width, String height, String color, String transform) {
        Div line = new Div();
        line.getStyle()
                .set("position", "absolute")
                .set("top", top)
                .set("left", left)
                .set("width", width)
                .set("height", height)
                .set("border", "2px solid " + color)
                .set("border-radius", "999px")
                .set("transform", transform)
                .set("box-sizing", "border-box")
                .set("pointer-events", "none");
        field.add(line);
    }

    private static void addPenaltyBox(Div field, String side) {
        Div box = new Div();
        box.getStyle()
                .set("position", "absolute")
                .set(side, "-2px")
                .set("left", "50%")
                .set("width", "44%")
                .set("height", "15%")
                .set("border", "2px solid #d1fae580")
                .set("border-" + side, "0")
                .set("transform", "translateX(-50%)")
                .set("box-sizing", "border-box")
                .set("pointer-events", "none");
        field.add(box);
    }

    private static void renderAttributeColumns(
            Div container,
            PlayerEntity player,
            boolean showGoalkeeping,
            Map<String, String> rolePriorities) {
        container.removeAll();
        Div columns = new Div();
        columns.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "repeat(auto-fit, minmax(170px, 1fr))")
                .set("gap", "16px")
                .set("align-items", "start");
        PlayerAttributeCatalog.categories(showGoalkeeping).forEach(category -> columns.add(attributeCategory(player, category, rolePriorities)));
        container.add(columns);
    }

    private static Div attributeCategory(
            PlayerEntity player,
            PlayerAttributeCatalog.AttributeCategory category,
            Map<String, String> rolePriorities) {
        Span title = new Span(attributeCategoryTitle(category));
        title.getStyle()
                .set("font-weight", "700")
                .set("padding-bottom", "6px")
                .set("border-bottom", "1px solid var(--lumo-contrast-20pct)");
        Div column = new Div(title);
        column.getStyle()
                .set("display", "flex")
                .set("flex-direction", "column")
                .set("gap", "4px");
        for (PlayerAttributeCatalog.AttributeDefinition attribute : category.attributes()) {
            Object value = attributeValue(player, attribute.columnName());
            column.add(attributeRow(attributeLabel(attribute), value, rolePriority(rolePriorities, attribute.columnName())));
        }
        return column;
    }

    private static Div attributeRow(String label, Object value, String rolePriority) {
        Span labelText = new Span(label);
        labelText.getStyle().set("color", "var(--lumo-secondary-text-color)");
        Span valueText = new Span(display(value));
        valueText.getStyle()
                .set("font-weight", "600")
                .set("text-align", "right")
                .set("color", scoreColor(value));
        Div row = new Div(labelText, valueText);
        row.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "1fr auto")
                .set("gap", "8px")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("line-height", "1.3")
                .set("padding", "2px 4px")
                .set("border-radius", "4px");
        if ("primary".equals(rolePriority)) {
            row.getStyle().set("background", "#dcfce7");
        } else if ("secondary".equals(rolePriority)) {
            row.getStyle().set("background", "#dbeafe");
        }
        return row;
    }

    private static Object attributeValue(PlayerEntity player, String columnName) {
        return columnName == null ? null : player.getColumnValue(columnName);
    }

    private static String rolePriority(Map<String, String> rolePriorities, String columnName) {
        return columnName == null ? null : rolePriorities.get(columnName.toLowerCase());
    }

    private static String scoreColor(Object value) {
        Long score = sortableLong(value);
        if (score == null) {
            return "var(--lumo-secondary-text-color)";
        }
        if (score <= 5) {
            return "#dc2626";
        }
        if (score <= 10) {
            return "#ea580c";
        }
        if (score <= 15) {
            return "#ca8a04";
        }
        return "#16a34a";
    }

    private static ComboBox<String> roleComboBox(String label, String phase) {
        ComboBox<String> comboBox = new ComboBox<>(label);
        comboBox.setItems(PlayerRoleAttributeCatalog.roles(phase));
        comboBox.setClearButtonVisible(true);
        comboBox.setWidth("260px");
        return comboBox;
    }

    private static Map<String, String> selectedRolePriorities(ComboBox<String> inPossessionRole, ComboBox<String> outOfPossessionRole) {
        if (inPossessionRole.getValue() != null && !inPossessionRole.getValue().isBlank()) {
            return PlayerRoleAttributeCatalog.priorities(PlayerRoleAttributeCatalog.IN_POSSESSION, inPossessionRole.getValue());
        }
        if (outOfPossessionRole.getValue() != null && !outOfPossessionRole.getValue().isBlank()) {
            return PlayerRoleAttributeCatalog.priorities(PlayerRoleAttributeCatalog.OUT_OF_POSSESSION, outOfPossessionRole.getValue());
        }
        return Map.of();
    }

    private static String attributeCategoryTitle(PlayerAttributeCatalog.AttributeCategory category) {
        String key = switch (category.name()) {
            case "Technical" -> "attr.technical";
            case "Set Pieces" -> "attr.setPieces";
            case "Mental" -> "attr.mental";
            case "Physical" -> "attr.physical";
            case "Goalkeeping" -> "attr.goalkeeping";
            case "Hidden Attributes" -> "attr.hidden";
            default -> category.name();
        };
        return Lang.get(key);
    }

    private static String attributeLabel(PlayerAttributeCatalog.AttributeDefinition attr) {
        return Lang.get(attr.displayName());
    }

    private static boolean isGoalkeeper(PlayerEntity player) {
        Integer goalkeeper = player.getGoalkeeper();
        return goalkeeper != null && goalkeeper >= 15;
    }

    private static int comparePlayerColumn(PlayerEntity left, PlayerEntity right, PlayerColumn column) {
        if (NUMERIC_SORT_COLUMNS.contains(column.key())) {
            if ("SALARY_WEEKLY_RAW".equals(column.key())) {
                return compareLongs(
                        roundedDisplayedWeeklySalary(column.value(left)),
                        roundedDisplayedWeeklySalary(column.value(right)));
            }
            return compareLongs(sortableLong(column.value(left)), sortableLong(column.value(right)));
        }
        return display(column.value(left)).compareToIgnoreCase(display(column.value(right)));
    }

    private static Long roundedDisplayedWeeklySalary(Object value) {
        Long pounds = sortableLong(value);
        return pounds == null ? null : roundDisplayedWeeklySalary(pounds);
    }

    private static long roundDisplayedWeeklySalary(long pounds) {
        if (pounds <= 0) {
            return 0;
        }
        long step;
        if (pounds < 500L) {
            step = 10L;
        } else if (pounds < 1_000L) {
            step = 50L;
        } else if (pounds < 10_000L) {
            step = 100L;
        } else if (pounds < 50_000L) {
            step = 500L;
        } else {
            step = 1_000L;
        }
        return Math.round(pounds / (double) step) * step;
    }

    private static long roundDisplayedWeeklySalaryCurrency(long amount) {
        long abs = Math.abs(amount);
        long step;
        if (abs < 500L) {
            step = 50L;
        } else if (abs < 1_000L) {
            step = 25L;
        } else if (abs < 10_000L) {
            step = 100L;
        } else if (abs < 50_000L) {
            step = 1_000L;
        } else {
            step = 5_000L;
        }
        return roundToNearest(amount, step);
    }

    private static long roundDisplayedCurrencyAmount(long amount) {
        long abs = Math.abs(amount);
        long step;
        if (abs < 25_000L) {
            step = 250L;
        } else if (abs < 100_000L) {
            step = 1_000L;
        } else if (abs < 1_000_000L) {
            step = 25_000L;
        } else if (abs < 10_000_000L) {
            step = 1_000_000L;
        } else {
            step = 1_000_000L;
        }
        return roundToNearest(amount, step);
    }

    private static long roundToNearest(long value, long step) {
        if (value == 0 || step <= 0) {
            return value;
        }
        return Math.round(value / (double) step) * step;
    }

    private static int compareClubColumn(ClubEntity left, ClubEntity right, String column) {
        if (NUMERIC_SORT_COLUMNS.contains(column)) {
            return compareLongs(sortableLong(clubColumnValue(left, column)), sortableLong(clubColumnValue(right, column)));
        }
        return display(clubColumnValue(left, column)).compareToIgnoreCase(display(clubColumnValue(right, column)));
    }

    private static int compareCompetitionColumn(CompetitionEntity left, CompetitionEntity right, String column) {
        if (NUMERIC_SORT_COLUMNS.contains(column)) {
            return compareLongs(sortableLong(competitionColumnValue(left, column)), sortableLong(competitionColumnValue(right, column)));
        }
        return display(competitionColumnValue(left, column)).compareToIgnoreCase(display(competitionColumnValue(right, column)));
    }

    private static int compareLongs(Long left, Long right) {
        if (left == null && right == null) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return Long.compare(left, right);
    }

    private static Long sortableLong(Object value) {
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String nullSafeValue(String value) {
        return value == null ? "" : value;
    }

    private static String nullSafe(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }

    private void checkDataIntegrity() {
        List<PlayerEntity> allPlayers = players.findAllPlayerEntities();
        DataIntegrityValidator.IntegrityReport report = integrityValidator.validate(
                allPlayers.size(), clubs.countClubs(), allPlayers);
        if (!report.valid()) {
            StringBuilder msg = new StringBuilder(Lang.get("notify.dataIntegrityWarning"));
            for (var issue : report.issues()) {
                if (issue.level() == DataIntegrityValidator.Level.ERROR) {
                    msg.append("\n- ").append(issue.message());
                }
            }
            Notification.show(msg.toString(), 15000, Notification.Position.TOP_CENTER);
        }
    }

    private static String trCurrencyLabel(MoneyCurrency currency) {
        if (Lang.isChinese()) {
            return switch (currency) {
                case POUND -> "英镑 (£)";
                case DOLLAR -> "美元 ($)";
                case EURO -> "欧元 (€)";
            };
        }
        return currency.label();
    }

    private static boolean sameText(String left, String right) {
        return left != null && right != null && left.equalsIgnoreCase(right);
    }

    private static String toColumnName(String fieldName) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < fieldName.length(); i++) {
            char ch = fieldName.charAt(i);
            if (Character.isUpperCase(ch)) {
                out.append('_').append(Character.toLowerCase(ch));
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static IntegerField intField(String label, Integer value, int min, int max) {
        IntegerField field = new IntegerField(label);
        field.setMin(min);
        field.setMax(max);
        field.setStep(1);
        field.setClearButtonVisible(true);
        field.setValue(value);
        return field;
    }

    private static ComboBox<String> comboBox(String label, List<String> items, String value) {
        ComboBox<String> comboBox = new ComboBox<>(label);
        comboBox.setItems(items);
        comboBox.setClearButtonVisible(true);
        comboBox.setAllowCustomValue(false);
        if (value != null && !value.isBlank()) {
            comboBox.setValue(value);
        }
        return comboBox;
    }

    private void createAttributeFields(Map<String, IntegerField> attributeFields, Div attributeLayout) {
        if (!attributeFields.isEmpty()) {
            return;
        }
        for (PlayerAttributeCatalog.AttributeCategory category : PlayerAttributeCatalog.filterCategories()) {
            VerticalLayout column = new VerticalLayout();
            column.setPadding(false);
            column.setSpacing(false);
            Span title = new Span(attributeFilterCategoryTitle(category.name()));
            title.getStyle()
                    .set("font-weight", "700")
                    .set("padding-bottom", "6px")
                    .set("border-bottom", "1px solid var(--lumo-contrast-20pct)")
                    .set("margin-bottom", "6px");
            column.add(title);
            for (PlayerAttributeCatalog.AttributeDefinition definition : category.attributes()) {
                String attributeColumn = definition.columnName();
                String key = category.name() + ":" + attributeColumn;
                IntegerField attribute = intField(definition.displayName(), playerFilter.attributeMinimums().getOrDefault(attributeColumn, 1), 1, 20);
                attribute.setWidthFull();
                attributeFields.put(key, attribute);
                column.add(attribute);
            }
            attributeLayout.add(column);
        }
    }

    private static boolean validPlayerFilter(
            IntegerField currentRepMin,
            IntegerField currentRepMax,
            IntegerField homeRepMin,
            IntegerField homeRepMax,
            IntegerField worldRepMin,
            IntegerField worldRepMax,
            IntegerField caMin,
            IntegerField caMax,
            IntegerField paMin,
            IntegerField paMax,
            IntegerField heightMin,
            IntegerField heightMax,
            Map<String, IntegerField> attributeFields) {
        for (IntegerField field : List.of(currentRepMin, currentRepMax, homeRepMin, homeRepMax, worldRepMin, worldRepMax)) {
            if (!validIntegerField(field, 1, 10000)) {
                return false;
            }
        }
        for (IntegerField field : List.of(caMin, caMax, paMin, paMax)) {
            if (!validIntegerField(field, 1, 200)) {
                return false;
            }
        }
        for (IntegerField field : List.of(heightMin, heightMax)) {
            if (!validIntegerField(field, 100, 230)) {
                return false;
            }
        }
        for (IntegerField field : attributeFields.values()) {
            if (!validIntegerField(field, 1, 20)) {
                return false;
            }
        }
        return validRange("Current reputation", defaultInt(currentRepMin.getValue(), 1), currentRepMax.getValue())
                && validRange("Home reputation", defaultInt(homeRepMin.getValue(), 1), homeRepMax.getValue())
                && validRange("World reputation", defaultInt(worldRepMin.getValue(), 1), worldRepMax.getValue())
                && validRange("CA", defaultInt(caMin.getValue(), 1), caMax.getValue())
                && validRange("PA", defaultInt(paMin.getValue(), 1), paMax.getValue())
                && validRange("Height", heightMin.getValue(), heightMax.getValue());
    }

    private static boolean validIntegerField(IntegerField field, int min, int max) {
        Integer value = field.getValue();
        if (value == null) {
            return true;
        }
        if (value < min || value > max) {
            Notification.show(field.getLabel() + Lang.get("validation.between", min, max), 5000, Notification.Position.TOP_CENTER);
            return false;
        }
        return true;
    }
    
    private static boolean validRange(String label, Integer min, Integer max) {
        if (min != null && max != null && min > max) {
            Notification.show(label + Lang.get("validation.minMax"), 5000, Notification.Position.TOP_CENTER);
            return false;
        }
        return true;
    }
    
    private static boolean validRange(String label, Long min, Long max) {
        if (min != null && max != null && min > max) {
            Notification.show(label + Lang.get("validation.minMax"), 5000, Notification.Position.TOP_CENTER);
            return false;
        }
        return true;
    }

    private static List<String> distinctColumnValues(List<ClubEntity> rows, String column) {
        return rows.stream()
                .map(row -> display(clubColumnValue(row, column)))
                .filter(value -> !value.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private static Object clubColumnValue(ClubEntity club, String column) {
        return switch (column) {
            case "NAME" -> club.getName();
            case "COMPETITION" -> club.getCompetition();
            case "NATION" -> club.getNation();
            case "REPUTATION" -> club.getReputation();
            case "BALANCE" -> club.getBalance();
            case "TRANSFER_BUDGET" -> club.getTransferBudget();
            case "PAYROLL_BUDGET" -> club.getPayrollBudget();
            default -> null;
        };
    }

    private static Object competitionColumnValue(CompetitionEntity competition, String column) {
        return switch (column) {
            case "NAME" -> competition.getName();
            case "NATION" -> competition.getNation();
            case "REPUTATION" -> competition.getReputation();
            case "GENDER" -> competition.getGender();
            default -> null;
        };
    }

    private static Integer defaultInt(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private static Map<String, Integer> selectedPositionMinimums(Map<String, PositionLevel> selectedPositions) {
        Map<String, Integer> out = new LinkedHashMap<>();
        selectedPositions.forEach((column, level) -> {
            if (level.minimum > 1) {
                out.put(column, level.minimum);
            }
        });
        return out;
    }

    private static Map<String, Integer> selectedAttributeMinimums(Map<String, IntegerField> attributeFields) {
        Map<String, Integer> out = new LinkedHashMap<>();
        attributeFields.forEach((key, field) -> {
            Integer value = defaultInt(field.getValue(), 1);
            if (value != null && value > 1) {
                String column = key.contains(":") ? key.substring(key.indexOf(':') + 1) : key;
                out.merge(column, value, Math::max);
            }
        });
        return out;
    }

    private static String positionLabel(String fieldName, PositionLevel level) {
        return displayName(fieldName) + " - " + level.label;
    }

    private static String filterPositionLabel(String shortName, PositionLevel level) {
        return shortName + "\n" + level.label;
    }

    private static String displayName(String fieldName) {
        return toColumnName(fieldName).replace('_', ' ');
    }

    private static String attributeFilterCategoryTitle(String categoryName) {
        if (PlayerAttributeCatalog.GOALKEEPING.equals(categoryName)) {
            return Lang.get("filterAttr.goalkeeper");
        }
        if ("Hidden Attributes".equals(categoryName)) {
            return Lang.get("filterAttr.hidden");
        }
        return categoryName;
    }

    private static void applyPositionColor(Button button, PositionLevel level) {
        button.getStyle()
                .set("background", level.color)
                .set("color", level.textColor)
                .set("border", "1px solid var(--lumo-contrast-20pct)");
    }

    private record PlayerColumn(String key, String header, Function<PlayerEntity, Object> valueProvider) {
        private Object value(PlayerEntity player) {
            return valueProvider.apply(player);
        }
    }

    private record GridColumn(String key, String header) {
    }

    private record DetailField(String label, Object value) {
    }

    private record PositionTile(String shortName, String fullName, Object value) {
    }

    private enum PositionLevel {
        CANNOT("Cannot play", 1, "#e5e7eb", "#111827"),
        CAN("Can play", 5, "#dc2626", "#ffffff"),
        COMPETENT("Is competent at", 9, "#f97316", "#111827"),
        ACCOMPLISHED("Is accomplished at", 15, "#fde047", "#111827"),
        NATURAL("Is natural at", 18, "#16a34a", "#ffffff");

        private final String label;
        private final int minimum;
        private final String color;
        private final String textColor;

        PositionLevel(String label, int minimum, String color, String textColor) {
            this.label = label;
            this.minimum = minimum;
            this.color = color;
            this.textColor = textColor;
        }

        private PositionLevel next() {
            PositionLevel[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        private static PositionLevel fromMinimum(Integer minimum) {
            if (minimum == null || minimum <= 1) {
                return CANNOT;
            }
            for (PositionLevel level : values()) {
                if (level.minimum == minimum) {
                    return level;
                }
            }
            return CANNOT;
        }

        private static PositionLevel fromScore(Object scoreValue) {
            Long score = sortableLong(scoreValue);
            if (score == null || score <= 4) {
                return CANNOT;
            }
            if (score <= 8) {
                return CAN;
            }
            if (score <= 14) {
                return COMPETENT;
            }
            if (score <= 17) {
                return ACCOMPLISHED;
            }
            return NATURAL;
        }
    }

    private static final class LongField {
        private final com.vaadin.flow.component.textfield.NumberField field;

        private LongField(String label, Long value) {
            field = new com.vaadin.flow.component.textfield.NumberField(label);
            field.setMin(0);
            field.setStep(1000);
            field.setClearButtonVisible(true);
            field.setValue(value == null ? null : value.doubleValue());
        }

        private com.vaadin.flow.component.textfield.NumberField field() {
            return field;
        }

        private Long value() {
            return field.getValue() == null ? null : field.getValue().longValue();
        }
    }
}
