/* global jQuery3, proxy, echarts, echartsJenkinsApi */

(function ($) {
    const CHART_ID = 'wng-trend';
    const CHART_SELECTOR = '#' + CHART_ID;
    const TOOL_SELECTOR = '#wng-trend-tool';
    const CHART_TYPE_SELECTOR = '#wng-trend-chart-type';
    const BUILDS_SELECTOR = '#wng-trend-builds';
    const AREA_SELECTOR = '#wng-trend-area';
    const AREA_CONTROL_SELECTOR = '#wng-trend-area-control';
    const ZERO_AXIS_SELECTOR = '#wng-trend-zero-axis';
    const FOOTER_SELECTOR = '.page-footer';
    const TOOL_ICON_SELECTOR = '.wng-app-bar__tool-icon';
    const HIDDEN_CLASS = 'jenkins-hidden';

    const MIN_CHART_HEIGHT = 300;
    const BOTTOM_MARGIN = 40;
    const CLICK_MARGIN = 30; // height of the legend and the data zoom
    const MIN_BUILDS = 2;
    const MAX_BUILDS = 500;
    const DEFAULT_NUMBER_OF_BUILDS = 50;

    // The trend page shows all tools of a run, so the settings are not stored per report ID. Only the chart type
    // is stored per tool, since each tool provides a different set of chart types. The style of the chart (filled areas
    // and start of the Y-axis) is stored per chart type, since each chart type has different default values.
    const STORAGE_PREFIX = 'wng-trend-';
    const TOOL_KEY = 'tool';
    const BUILDS_KEY = 'builds';
    const CHART_KEY = 'chart-';
    const AREA_KEY = 'area-';
    const ZERO_AXIS_KEY = 'zero-axis-';

    let resizeTimeout;
    let buildNumbers = []; // numbers of the builds on the X-axis
    let chartModel = null; // model of the visible chart with the default style

    function readStorage(key) {
        try {
            return localStorage.getItem(STORAGE_PREFIX + key);
        }
        catch (e) {
            return null;
        }
    }

    function writeStorage(key, value) {
        try {
            localStorage.setItem(STORAGE_PREFIX + key, value);
        }
        catch (e) {
            // ignore: settings are not persisted if the storage is not available
        }
    }

    function hasOption(selector, value) {
        return value !== null && $(selector + ' option').filter(function () {
            return this.value === value;
        }).length > 0;
    }

    function getSelectedTool() {
        return $(TOOL_SELECTOR).val();
    }

    // Shows the icon of the selected tool next to the select box and hides the icons of all other tools.
    function showToolIcon() {
        const tool = getSelectedTool();
        $(TOOL_ICON_SELECTOR).each(function () {
            $(this).toggleClass(HIDDEN_CLASS, this.getAttribute('data-tool') !== tool);
        });
    }

    function getAvailableCharts() {
        const charts = $(TOOL_SELECTOR + ' option:selected').attr('data-charts') || '';
        return charts.split(' ').filter(chart => chart.length > 0);
    }

    // Shows only the chart types that are available for the selected tool, and selects the stored chart type of
    // this tool (or the default chart type of the tool if nothing has been stored yet).
    function updateChartTypes() {
        const available = getAvailableCharts();
        $(CHART_TYPE_SELECTOR + ' option').each(function () {
            const isAvailable = available.includes(this.value);
            this.disabled = !isAvailable;
            this.hidden = !isAvailable;
        });

        const stored = readStorage(CHART_KEY + getSelectedTool());
        const defaultChart = $(TOOL_SELECTOR + ' option:selected').attr('data-default-chart');
        $(CHART_TYPE_SELECTOR).val(available.includes(stored) ? stored : defaultChart);
    }

    function getNumberOfBuilds() {
        const parsed = parseInt($(BUILDS_SELECTOR).val(), 10);
        if (isNaN(parsed)) {
            return DEFAULT_NUMBER_OF_BUILDS;
        }
        return Math.max(MIN_BUILDS, Math.min(MAX_BUILDS, parsed));
    }

    function initializeControls() {
        const storedTool = readStorage(TOOL_KEY);
        if (hasOption(TOOL_SELECTOR, storedTool)) {
            $(TOOL_SELECTOR).val(storedTool);
        }
        showToolIcon();
        updateChartTypes();

        const storedBuilds = parseInt(readStorage(BUILDS_KEY), 10);
        $(BUILDS_SELECTOR).val(isNaN(storedBuilds) ? DEFAULT_NUMBER_OF_BUILDS : storedBuilds);
    }

    function readConfiguration() {
        return {
            tool: getSelectedTool(),
            chart: $(CHART_TYPE_SELECTOR).val(),
            numberOfBuilds: getNumberOfBuilds()
        };
    }

    function persistConfiguration(configuration) {
        writeStorage(TOOL_KEY, configuration.tool);
        writeStorage(CHART_KEY + configuration.tool, configuration.chart);
        writeStorage(BUILDS_KEY, String(configuration.numberOfBuilds));
    }

    function getFooterHeight() {
        const footer = document.querySelector(FOOTER_SELECTOR);
        return footer ? footer.getBoundingClientRect().height : 0;
    }

    function fitChartToViewport() {
        const element = document.querySelector(CHART_SELECTOR);
        if (!element) {
            return;
        }
        const top = element.getBoundingClientRect().top;
        const availableHeight = window.innerHeight - top - getFooterHeight() - BOTTOM_MARGIN;
        element.style.height = Math.max(availableHeight, MIN_CHART_HEIGHT) + 'px';
    }

    function resizeChart() {
        fitChartToViewport();
        const element = document.querySelector(CHART_SELECTOR);
        if (element && element.echart) {
            element.echart.resize();
        }
    }

    // Returns the URL of this page for another build. Only the end of the path (<build>/<tab>/trend) is considered, so
    // it does not matter if the page has been opened with a build number or a permalink (e.g. lastSuccessfulBuild).
    function getUrlForBuild(buildNumber) {
        return window.location.pathname.replace(/\/[^/]+(\/[^/]+\/trend\/?)$/, '/' + buildNumber + '$1');
    }

    // Opens the trend page of the clicked build. The build is identified by its position on the X-axis, since the
    // labels of the X-axis are display names that are not necessarily unique.
    function openClickedBuild(event) {
        const chart = document.getElementById(CHART_ID).echart;
        const isLegendOrDataZoom = event.offsetY <= CLICK_MARGIN || chart.getHeight() - event.offsetY <= CLICK_MARGIN;
        if (isLegendOrDataZoom) {
            return;
        }
        const index = chart.convertFromPixel('grid', [event.offsetX, event.offsetY])[0];
        const buildNumber = buildNumbers[index];
        if (buildNumber) {
            window.location.assign(getUrlForBuild(buildNumber));
        }
    }

    function readStyleOption(key, defaultValue) {
        const stored = readStorage(key + $(CHART_TYPE_SELECTOR).val());
        return stored === null ? defaultValue : stored === 'true';
    }

    // Shows the stored style of the selected chart type, or the default style of the chart if nothing has been stored
    // yet. Charts with stacked series always use filled areas, so the corresponding checkbox is hidden.
    function updateStyleControls() {
        const isStacked = chartModel.series.some(series => series.stack);
        $(AREA_CONTROL_SELECTOR).toggleClass(HIDDEN_CLASS, isStacked);
        const isAreaChart = echartsJenkinsApi.isAreaChart(chartModel);
        $(AREA_SELECTOR).prop('checked', isStacked ? isAreaChart : readStyleOption(AREA_KEY, isAreaChart));
        $(ZERO_AXIS_SELECTOR).prop('checked', readStyleOption(ZERO_AXIS_KEY, chartModel.zeroBasedYAxis));
    }

    // Renders the chart with the selected style.
    function drawChart() {
        const element = document.getElementById(CHART_ID);
        const existing = echarts.getInstanceByDom(element);
        if (existing) {
            existing.dispose();
        }
        const styledModel = echartsJenkinsApi.applyLineChartStyle(chartModel, {
            areaChart: $(AREA_SELECTOR).is(':checked'),
            zeroBasedYAxis: $(ZERO_AXIS_SELECTOR).is(':checked')
        });
        echartsJenkinsApi.renderConfigurableZoomableTrendChart(CHART_ID, styledModel, null, null);
        element.echart.getZr().on('click', openClickedBuild);
        resizeChart();
    }

    // Some browsers show a text cursor after a click on the label of a checkbox. Selected text is not changed.
    function removeTextCursor() {
        const selection = window.getSelection();
        if (selection && selection.isCollapsed) {
            selection.removeAllRanges();
        }
    }

    // Stores the changed style and renders the same model again: the visible series and the zoom are not changed.
    function changeStyle(key, checkbox) {
        removeTextCursor();
        writeStorage(key + $(CHART_TYPE_SELECTOR).val(), String(checkbox.checked));
        if (chartModel === null) {
            return;
        }
        const {legend, dataZoom} = document.getElementById(CHART_ID).echart.getOption();
        drawChart();
        document.getElementById(CHART_ID).echart.setOption({
            legend: {selected: legend[0].selected},
            dataZoom: dataZoom.map(zoom => ({start: zoom.start, end: zoom.end}))
        });
    }

    let latestTrendRequest = 0;

    function renderTrendChart() {
        fitChartToViewport();
        const configuration = readConfiguration();
        $(BUILDS_SELECTOR).val(configuration.numberOfBuilds); // the value might have been limited
        persistConfiguration(configuration);
        const request = ++latestTrendRequest;
        proxy.getTrendChart(JSON.stringify(configuration), function (t) {
            if (request !== latestTrendRequest) {
                return;
            }
            // the model is serialized on the server, so the response is a JSON string that contains JSON
            chartModel = typeof t.responseJSON === 'string' ? JSON.parse(t.responseJSON) : t.responseJSON;
            buildNumbers = chartModel.buildNumbers;
            updateStyleControls();
            drawChart();
        });
    }

    $(document).ready(function () {
        initializeControls();
        renderTrendChart();

        $(TOOL_SELECTOR).on('change', function () {
            showToolIcon();
            updateChartTypes();
            renderTrendChart();
        });
        $([CHART_TYPE_SELECTOR, BUILDS_SELECTOR].join(', ')).on('change', function () {
            renderTrendChart();
        });

        $(AREA_SELECTOR).on('change', function () {
            changeStyle(AREA_KEY, this);
        });
        $(ZERO_AXIS_SELECTOR).on('change', function () {
            changeStyle(ZERO_AXIS_KEY, this);
        });

        $(window).on('resize', function () {
            clearTimeout(resizeTimeout);
            resizeTimeout = setTimeout(resizeChart, 150);
        });
    });
})(jQuery3);
