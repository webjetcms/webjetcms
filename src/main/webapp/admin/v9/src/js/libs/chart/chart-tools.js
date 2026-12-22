import { createWebjetDteJsTree } from '../../web-components/webjet-dte-jstree';

//Use to identified in URL what type of data we want
export const ChartType = {
    Line: "line",
    Bar_Vertical: "bar_vertical",
    Bar_Horizontal: "bar_horizontal",
    Pie_Classic: "pie_classic",
    Pie_Donut: "pie_donut",
    Double_Pie: "double_pie",
    Word_Cloud: "word_cloud",
    Tree: "tree",
    Table: "table",
    Not_Chart: "not_chart"
}

//! string must stay as they are, because they are used as day format type
export const DateType = {
    Seconds: "second",
    Minutes: "minute",
    Hours: "hour",
    Days: "day",
    Weeks: "week",
    Months: "month",
    Day_1: "day_1",
    Auto: "auto"
}

function throwConstructorError(className, paramName) {
    throw new Error(`${className}: ${paramName} is required`);
}

/**
 * Object (chart form) representing LINE type chart
 */
export class LineChartForm {

    constructor(yAxeName_or_config, xAxeName, chartTitle, chartDivId, chartData, dateType, legendTransformationFn = null, hideEmpty = true) {

        //console.log(typeof yAxeName_or_config === "object", yAxeName_or_config.yAxeName));

        if(typeof yAxeName_or_config === "object" && Array.isArray(yAxeName_or_config) === false) {
            this.initFromConfig(yAxeName_or_config);
        } else {
            console.warn("Deprecated constructor signature. Use config object instead.");
            this.initFromConfig({
                yAxeNames: yAxeName_or_config,
                xAxeName: xAxeName,
                chartTitle: chartTitle,
                chartDivId: chartDivId,
                chartData: chartData,
                dateType: dateType,
                legendTransformationFn: legendTransformationFn,
                hideEmpty: hideEmpty
            });
        }
    }

    initFromConfig(config) {
        if (config.yAxeNames == null || config.yAxeNames === undefined) throwConstructorError("LineChartForm", "yAxeName");
        if (!config.xAxeName) throwConstructorError("LineChartForm", "xAxeName");
        if (!config.chartDivId) throwConstructorError("LineChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("LineChartForm", "chartData");

         Object.assign(this, {
            yAxeNames: config.yAxeNames,
            xAxeName: config.xAxeName,
            chartTitle: config.chartTitle,
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            dateType: config.dateType == null ? DateType.Auto : config.dateType,
            legendTransformationFn: config.legendTransformationFn,
            hideEmpty: config.hideEmpty == null ? true : config.hideEmpty,
            colorScheme: config.colorScheme
        });
    }
}

/**
 * Object (chart form) representing BAR type chart
 */
export class BarChartForm {

    constructor(yAxeName_or_config, xAxeName, chartTitle, chartDivId, chartData, horizontal = true) {
        if(typeof yAxeName_or_config === "object") {
            this.initFromConfig(yAxeName_or_config);
        } else {
            console.warn("Deprecated constructor signature. Use config object instead.");
            this.initFromConfig({
                yAxeName: yAxeName_or_config,
                xAxeName: xAxeName,
                chartTitle: chartTitle,
                chartDivId: chartDivId,
                chartData: chartData,
                horizontal: horizontal
            });
        }
    }

    initFromConfig(config) {
        if (!config.yAxeName) throwConstructorError("BarChartForm", "yAxeName");
        if (!config.xAxeName) throwConstructorError("BarChartForm", "xAxeName");
        if (!config.chartDivId) throwConstructorError("BarChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("BarChartForm", "chartData");

        Object.assign(this, {
            yAxeName: config.yAxeName,
            xAxeName: config.xAxeName,
            chartTitle: config.chartTitle,
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            horizontal: config.horizontal == null ? true : config.horizontal,
            categoryLabelField: config.categoryLabelField,
            tooltipAriaLabel: config.tooltipAriaLabel,
            colorByValue: config.colorByValue === true,
            colorScheme: config.colorScheme
        });
    }
}

/**
 * Object (chart form) representing PIE type chart
 */
export class PieChartForm {

    constructor(yAxeName_or_config, xAxeName, chartTitle, chartDivId, chartData, labelKey, labelTransformationFn = null, innerRadius = 50, leftLegendPosition = false) {
        if(typeof yAxeName_or_config === "object") {
            this.initFromConfig(yAxeName_or_config);
        } else {
            console.warn("Deprecated constructor signature. Use config object instead.");
            this.initFromConfig({
                yAxeName: yAxeName_or_config,
                xAxeName: xAxeName,
                chartTitle: chartTitle,
                chartDivId: chartDivId,
                chartData: chartData,
                labelKey: labelKey,
                labelTransformationFn: labelTransformationFn,
                innerRadius: innerRadius,
                leftLegendPosition: leftLegendPosition
            });
        }
    }

    initFromConfig(config) {
        if (!config.yAxeName) throwConstructorError("PieChartForm", "yAxeName");
        if (!config.xAxeName) throwConstructorError("PieChartForm", "xAxeName");
        if (!config.chartDivId) throwConstructorError("PieChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("PieChartForm", "chartData");

        Object.assign(this, {
            yAxeName: config.yAxeName,
            xAxeName: config.xAxeName,
            chartTitle: config.chartTitle,
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            labelKey: config.labelKey,
            labelTransformationFn: config.labelTransformationFn,
            tooltipAriaLabel: config.tooltipAriaLabel,
            innerRadius: config.innerRadius == null ? 50 : config.innerRadius,
            leftLegendPosition: config.leftLegendPosition == null ? false : config.leftLegendPosition,
            legendValueText: config.legendValueText,
            colorScheme: config.colorScheme
        });
    }
}

/**
 * Object (chart form) representing PIE type chart BUT with two series (inner and outer)
 */
export class DoublePieChartForm {

    constructor(yAxeName_inner_or_config, yAxeName_outer, xAxeName, chartTitle, chartDivId, chartData, labelSeries = null, labelKey = null) {
        if(typeof yAxeName_inner_or_config === "object") {
            this.initFromConfig(yAxeName_inner_or_config);
        } else {
            console.warn("Deprecated constructor signature. Use config object instead.");
            this.initFromConfig({
                yAxeName_inner: yAxeName_inner_or_config,
                yAxeName_outer: yAxeName_outer,
                xAxeName: xAxeName,
                chartTitle: chartTitle,
                chartDivId: chartDivId,
                chartData: chartData,
                labelSeries: labelSeries,
                labelKey: labelKey
            });
        }
    }

    initFromConfig(config) {
        if (!config.yAxeName_inner) throwConstructorError("DoublePieChartForm", "yAxeName_inner");
        if (!config.yAxeName_outer) throwConstructorError("DoublePieChartForm", "yAxeName_outer");
        if (!config.xAxeName) throwConstructorError("DoublePieChartForm", "xAxeName");
        if (!config.chartDivId) throwConstructorError("DoublePieChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("DoublePieChartForm", "chartData");

        Object.assign(this, {
            yAxeName_inner: config.yAxeName_inner,
            yAxeName_outer: config.yAxeName_outer,
            xAxeName: config.xAxeName,
            chartTitle: config.chartTitle,
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            labelSeries: config.labelSeries,
            tooltipAriaLabel: config.tooltipAriaLabel,
            labelKey: config.labelKey,
            colorScheme: config.colorScheme
        });
    }
}

export class WordCloudChartForm {
    constructor(config) {
        this.initFromConfig(config);
    }

    initFromConfig(config) {
        if (!config.chartDivId) throwConstructorError("WordCloudChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("WordCloudChartForm", "chartData");

        Object.assign(this, {
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            chartTitle: config.chartTitle,
            xAxeName: config.xAxeName,
            yAxeName: config.yAxeName,
            mode: config.mode == null ? "word" : config.mode,
        });
    }
}

export class TreeChartForm {
    constructor(config) {
        this.initFromConfig(config);
    }

    initFromConfig(config) {
        if (!config.chartDivId) throwConstructorError("TreeChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("TreeChartForm", "chartData");

        Object.assign(this, {
            chartDivId: config.chartDivId,
            chartData: config.chartData,
            chartTitle: config.chartTitle,
            valueField: config.valueField == null ? "value" : config.valueField,
            categoryField: config.categoryField == null ? "name" : config.categoryField,
            childDataField: config.childDataField == null ? "children" : config.childDataField,
            initialDepth: config.initialDepth == null ? 10 : config.initialDepth,
            downDepth: config.downDepth == null ? 1 : config.downDepth,
            topDepth: config.topDepth == null ? 0 : config.topDepth,
            singleBranchOnly: config.singleBranchOnly == null ? false : config.singleBranchOnly,
            labelText: config.labelText,
            tooltipText: config.tooltipText == null ? "{category}: [bold]{sum}[/]" : config.tooltipText,
            colorScheme: config.colorScheme
        });
    }
}

export class TableChartForm {
    constructor(config) {
        this.initFromConfig(config);
    }

    initFromConfig(config) {
        if (config.paramsNames == null || config.paramsNames === undefined || Array.isArray(config.paramsNames) == false) throwConstructorError("TableChartForm", "paramsNames");
        if (!config.chartDivId) throwConstructorError("TableChartForm", "chartDivId");
        if (config.chartData == null || config.chartData === undefined) throwConstructorError("TableChartForm", "chartData");

        Object.assign(this, {
            paramsNames: config.paramsNames,
            chartDivId: config.chartDivId,
            chartTitle: config.chartTitle,
            chartData: config.chartData,
            colorScheme: config.colorScheme,

            // PERMANENT
            isCustomChart: true
        });
    }
}

// All charts
const lightTheme_labelColor = "#1f2022";
const darkTheme_labelColor = "#ffffff";

// Pie chart
const lightTheme_pieChart_tickColor = "#1f2022";
const darkTheme_pieChart_tickColor = "#ffffff";

// Bar chart
const barChart_strokeColor = "#DDDFE6";

// Line chart
const lineChart_strokeColor = "#DDDFE6";
const lineChart_legendMaxTextLength = 30;

const blue40 = "#8FA3FF";
const green30 = "#51DCBD";
const yellow30 = "#F6BE3F";
const red40 = "#FF8389";
const ocen30 = "#76D4EB";
const set1 = [blue40, green30, yellow30, red40, ocen30];

const blue50 = "#6486FF";
const green40 = "#00BE9F";
const yellow40 = "#D5A000";
const red50 = "#FF4B58";
const ocen40 = "#3AB7D0";
const set2 = [blue50, green40, yellow40, red50, ocen40];

const blue60 = "#0063FB";
const green50 = "#00A186";
const yellow50 = "#B48700";
const red60 = "#E00028";
const ocen50 = "#009CB4";
const set3 = [blue60, green50, yellow50, red60, ocen50];

const blue70 = "#0049BE";
const green60 = "#007E69";
const yellow60 = "#8E6A00";
const red70 = "#A9001C";
const ocen60 = "#007B8E";
const set4 = [blue70, green60, yellow60, red70, ocen60];

const blue80 = "#003289";
const green70 = "#005E4D";
const yellow70 = "#6A4E00";
const red80 = "#790011";
const ocen70 = "#005B6A";
const set5 = [blue80, green70, yellow70, red80, ocen70];

const setBlue = [blue40, blue50, blue60, blue70, blue80];
const setGreen = [green30, green40, green50, green60, green70];
const setRed = [red40, red50, red60, red70, red80];
const setYellow = [yellow30, yellow40, yellow50, yellow60, yellow70];

/**
 * Creates a tooltip whose text uses whichever of black or white has higher contrast.
 * Recalculates the text color whenever the tooltip background changes.
 * @param {am5.Root} root chart root
 * @param {Object} settings tooltip settings
 * @returns {am5.Tooltip} tooltip with adaptive text color
 */
function createChartTooltip(root, settings) {
    const tooltip = am5.Tooltip.new(root, { ...settings, autoTextColor: false });
    if (settings.labelAriaLabel) {
        // Avoid mirroring the decoded canvas text via innerHTML on role=tooltip.
        tooltip.label.setAll({ role: undefined, ignoreFormatting: true });
        tooltip.set("readerAnnounce", true);
    }
    const background = tooltip.get("background");
    const updateTextColor = (color) => {
        if (!color) return;
        const channels = [color.r, color.g, color.b].map(value => {
            const channel = value / 255;
            return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
        });
        const luminance = channels[0] * 0.2126 + channels[1] * 0.7152 + channels[2] * 0.0722;
        const blackContrast = (luminance + 0.05) / 0.05;
        const whiteContrast = 1.05 / (luminance + 0.05);
        tooltip.label.set("fill", am5.color(blackContrast >= whiteContrast ? 0x000000 : 0xffffff));
    };
    background.on("fill", updateTextColor);
    updateTextColor(background.get("fill"));
    return tooltip;
}

/**
 * Object to store chart date axe configuration values 'timeUnit' & 'count'
 */
class DateAxisInterval {
    constructor(timeUnit, count) {
        this.timeUnit = timeUnit;
        this.count = count;
    }
}

function trimLegendText(text, maxLength = lineChart_legendMaxTextLength) {
    if (text == null) return "";

    const normalized = String(text).trim();
    if (normalized.length <= maxLength) return normalized;

    return normalized.slice(0, maxLength) + "...";
}

//Set component visibility based on selected option
export function setVisibility(selectedOption) {
    if(selectedOption == "graph") {
        $("#tableDiv").toggle(false);
        $("#tableDiv_2").toggle(false);
        $("#graphsDiv").toggle(true);
        $("#graphsDiv_2").toggle(true);
    } else if(selectedOption == "table") {
        $("#tableDiv").toggle(true);
        $("#tableDiv_2").toggle(true);
        $("#graphsDiv").toggle(false);
        $("#graphsDiv_2").toggle(false);
        $("#loader").toggle(false);
    } else if(selectedOption == "tableGraph") {
        $("#tableDiv").toggle(true);
        $("#tableDiv_2").toggle(true);
        $("#graphsDiv").toggle(true);
        $("#graphsDiv_2").toggle(true);
    }
}

/**
 * Return daterange:timestamp-timestamp from top search bar
 */
export function getDateRange(defaultRangeDaysValue) {
    return getDateRangeWithName("dayDate", defaultRangeDaysValue);
}

/**
 * Return daterange:timestamp-timestamp from top search bar
 */
export function getDateRangeWithName(name, defaultRangeDaysValue) {
    var daterange = "";

    var from = $("div.md-breadcrumb .dt-filter-from-" + name).val();
    if (typeof from == "undefined") from = '';
    var to = $("div.md-breadcrumb .dt-filter-to-" + name).val();
    if (typeof to == "undefined") to = '';

    if(from == '' && to == '') {
        //If set default date range is invalid, set ra nge to 30 days
        if(defaultRangeDaysValue == undefined || defaultRangeDaysValue == null || isNaN(defaultRangeDaysValue) || defaultRangeDaysValue < 1) return ""; //Default range only if user want -> BE has own default range and protection

        //Use default values
        let defaultEndDate = new Date().getTime();
        let defaultStartDate = defaultEndDate - (60*60*24*defaultRangeDaysValue*1000); //-30 dni
        from = WJ.formatDate(defaultStartDate);
        to = WJ.formatDate(defaultEndDate);
    }
    daterange = "daterange:";
    if (from != '') daterange += moment(from, "L HH:mm:ss").valueOf();

    if (to != '') {
        daterange += "-"
        daterange += moment(to, "L HH:mm:ss").valueOf();
    }

    return daterange;
}

const STAT_FILTER_STORAGE_KEY = "webjet.apps.stat.filter";
const STAT_DATE_RANGE_STORAGE_KEY = "webjet.apps.stat.filter.dateRange";
const STAT_DATE_RANGE_INPUTS = [".dt-filter-from-dayDate", ".dt-filter-to-dayDate"];

/** Refresh a report's line charts together and discard superseded responses. */
export function createLineChartLoader(endpoint, charts) {
    const chartsReady = window.initAmcharts();
    let latest;
    return async function load(params) {
        WJ.showLoader();
        const request = Promise.all(charts.map(chart => $.getJSON(endpoint, { ...params, ...chart.params })));
        latest = request;
        try {
            const [results] = await Promise.all([request, chartsReady]);
            if (request !== latest) return;
            if (results.some(result => !result || !Object.values(result).every(Array.isArray))) {
                throw new Error("Invalid line chart data");
            }
            $("#graphsDiv").prop("hidden", false);
            await Promise.all(charts.map((chart, index) => {
                const chartData = convertDataForLineChart(results[index]);
                if (chart.form) {
                    chart.form.chartData = chartData;
                    return updateChart(chart.form);
                }
                chart.form = new LineChartForm({
                    yAxeNames: getLineChartYAxeNameObjs([chart.field], [chart.label]),
                    xAxeName: "dayDate", chartTitle: chart.title, chartDivId: chart.id, chartData
                });
                return createAmchart(chart.form);
            }));
        } catch (error) {
            if (request !== latest) return;
            $("#graphsDiv").prop("hidden", true);
            WJ.notifyError(WJ.translate("datatables.error.title.js"), WJ.translate("datatables.error.network.js"));
        } finally {
            if (request === latest) WJ.hideLoader();
        }
    };
}

/** Capture the period in onXhr, when the table accepts new rows. */
export function getAppliedDateRange(table) {
    return table.DATA.urlLatestParams.find(param => param.name === "searchDayDate")?.value ?? "";
}

/** A detail link overrides both saved bounds, including an explicitly cleared range. */
export function getDetailSearchCriteria(criteria, dayDate, format = "L") {
    const [, from, to] = /^daterange:(\d{1,13})?(?:-(\d{1,13}))?$/.exec(dayDate) || [];
    const hasRange = (from || to) && !(from && to && Number(from) > Number(to));
    if (dayDate === "" || hasRange) {
        return {
            ...criteria,
            [STAT_DATE_RANGE_INPUTS[0]]: from ? moment(Number(from)).format(format) : "",
            [STAT_DATE_RANGE_INPUTS[1]]: to ? moment(Number(to)).format(format) : ""
        };
    }

    // Older links may omit the period or contain a literal "undefined".
    if (!criteria || format === "L") return criteria;
    const result = { ...criteria };
    for (const name of STAT_DATE_RANGE_INPUTS) {
        if (result[name]) result[name] = moment(result[name], "L").format(format);
    }
    return result;
}

/** Keep the detail link in sync with the filters applied on the page. */
export function saveDetailSearchCriteria(DATA, params, dateParam = "dayDate") {
    saveSearchCriteria(DATA);
    const url = new URL(window.location.href);
    url.searchParams.set(dateParam, getDateRange(null));
    for (const [name, value] of Object.entries(params)) url.searchParams.set(name, value);
    window.history.replaceState(window.history.state, "", url);
}

/**
 * Save the last search criteria so all statistics pages can reuse them.
 * Date range values are persisted in local storage, while other filters remain in session storage.
 * @param {Object|string} DATA DataTable configuration object or filter container selector.
 * @param {string} dateRangeStorageKey Local storage key used for the date range.
 */
export function saveSearchCriteria(DATA, dateRangeStorageKey = STAT_DATE_RANGE_STORAGE_KEY) {
    var inputs = [...STAT_DATE_RANGE_INPUTS, "#rootDir", "#botFilterOut", "#searchUrl", ".dt-filter-lastLogon", "#searchEngineSelect", "#webPageSelect"];
    var specialInputs = ["#searchEngineSelect", "#webPageSelect"]; //Resetting the value of this field is handed specialy
    var defaultSearch = {};
    var isWebPageValueValid = true;
    var isSearchEngineValueValid = true;
    var filterContainerSelector = typeof DATA === "string" ? DATA : "#" + DATA.id + "_extfilter";

    //!! it's impotatnt step, without merge we will lose set params from another page
    let oldDefaultSearch = JSON.parse( window.sessionStorage.getItem(STAT_FILTER_STORAGE_KEY) );
    if(oldDefaultSearch == null) oldDefaultSearch = {};

    var inputNotIncludedinCurrentPage = [];
    for (const name of inputs) {
        var $input = $(filterContainerSelector + " " + name);

        //! very importatnt we need to know, what input's are not included in this page
        //If input is not included in this page, we dont want to work with it
        if(!($input.length > 0)) {
            inputNotIncludedinCurrentPage[inputNotIncludedinCurrentPage.length] = name;
            continue;
        }

        var value = $input.val();

        //console.log("saveSearchCriteria: name=", name, "value=", value, "input=", $input);
        if ("true"===value) {
            //it's checkbox
            value = $input.is(":checked");
            //console.log("CHECKBOX value=", value, "name=", name);
        }
        if ("#rootDir"===name) {
            if (value == null) {
                value = "-1";
                $input.val(value);
            }
            //console.log("text=", $input.parent().find(".dt-tree-container .input-group input").val());
            defaultSearch[name+"-text"] = $input.attr("data-text");
            defaultSearch[name+"-domain"] = $("#header\\.currentDomain").val();
        }

        if("#webPageSelect" === name) {
            var $input = $(name);
            if($input.length>0) {
                let val = $input.find(":selected").val();
                let text = $input.find(":selected").text();
                //Both value and key must be valid
                if(isStringParamValid(text) && isNumberParamValid(val, false)) {
                    //Sect value if valid
                    defaultSearch[name + "-text"] = text;
                }
                //Else, selected value is NOT valid
                else isWebPageValueValid = false;
            } //Else, this page does NOT contain webPageSelect
        }

        if("#searchEngineSelect" === name) {
            var $input = $(name);
            if($input.length > 0) {
                let val = $input.find(":selected").val();
                let text = $input.find(":selected").text();
                //Both value and key must be valid
                if(isStringParamValid(text) && isStringParamValid(val)) {
                    //Sect value if valid
                    defaultSearch[name + "-text"] = text;
                }
                //Else, selected value is NOT valid
                else isSearchEngineValueValid = false;
            } //Else, this page does NOT contain webPageSelect
        }

        //console.log("saveSearchForm, name=", name, "value=", value);

        //This value means that input wasnt set OR user remove value from input aka turn it OFF
        //Inputs that we wont put inside of defaultSearch will not be set
        if (value != null && value != "" && value != "-1" && value != "false") {
            defaultSearch[name] = value;
        }
    }

    //Inicialize oldDefaultSearch
    if(oldDefaultSearch == undefined || oldDefaultSearch == null) oldDefaultSearch = {};
    //Merge old object with new one
    let mergeDefaultSearch = Object.assign(oldDefaultSearch, defaultSearch);

    //Loop all inputs, if input is NOT in defaultSearch, but is in mergeDefaultSearch, remove it from mergeDefaultSearch (because merge will leave it there)
    //This can be empty values like ""/null/undefined,false etc.
    for (const name of inputs) {
        if(specialInputs.includes(name)) continue; //Dont do this for special inputs, this inputs must be handled special way webPageSelect/searchEngineSelect
        if(inputNotIncludedinCurrentPage.includes(name)) continue; //Dont touch input's not ibcluded in this page

        if(!defaultSearch.hasOwnProperty(name) && mergeDefaultSearch.hasOwnProperty(name))
            delete mergeDefaultSearch[name];
    }

    //Handle special input webPageSelect
    if(!isWebPageValueValid) {
        if(mergeDefaultSearch.hasOwnProperty("#webPageSelect"))
            delete mergeDefaultSearch["#webPageSelect"];
        if(mergeDefaultSearch.hasOwnProperty("#webPageSelect-text"))
            delete mergeDefaultSearch["#webPageSelect-text"];
    }

    //Handle special input searchEngineSelect
    if(!isSearchEngineValueValid) {
        if(mergeDefaultSearch.hasOwnProperty("#searchEngineSelect"))
            delete mergeDefaultSearch["#searchEngineSelect"];
        if(mergeDefaultSearch.hasOwnProperty("#searchEngineSelect-text"))
            delete mergeDefaultSearch["#searchEngineSelect-text"];
    }

    if(STAT_DATE_RANGE_INPUTS.some(name => !inputNotIncludedinCurrentPage.includes(name))) {
        var dateRangeSearch = {};
        for (const name of STAT_DATE_RANGE_INPUTS) {
            if(defaultSearch.hasOwnProperty(name)) {
                const date = moment(defaultSearch[name], "L");
                if(date.isValid()) dateRangeSearch[name] = date.format("YYYY-MM-DD");
            }
            delete mergeDefaultSearch[name];
        }

        var dateRangeJson = JSON.stringify(dateRangeSearch);
        if(dateRangeJson != "{}") window.localStorage.setItem(dateRangeStorageKey, dateRangeJson);
        else window.localStorage.removeItem(dateRangeStorageKey);
    }

    //Set new object
    var json = JSON.stringify(mergeDefaultSearch);
    if (json != "{}") window.sessionStorage.setItem(STAT_FILTER_STORAGE_KEY, json);
    else window.sessionStorage.removeItem(STAT_FILTER_STORAGE_KEY);
}

/**
 * Gets saved search criteria from session storage and the persistent date range from local storage.
 * @param {string} dateRangeStorageKey Local storage key used for the date range.
 * @returns
 */
export function getSearchCriteria(dateRangeStorageKey = STAT_DATE_RANGE_STORAGE_KEY) {
    var defaultSearch = window.sessionStorage.getItem(STAT_FILTER_STORAGE_KEY);
    if ("{}"==defaultSearch) defaultSearch = null;
    if (defaultSearch != null) defaultSearch = JSON.parse(defaultSearch);

    var dateRangeSearch = window.localStorage.getItem(dateRangeStorageKey);
    if (dateRangeSearch != null && "{}"!=dateRangeSearch) {
        if (defaultSearch == null) defaultSearch = {};
        for (const name of STAT_DATE_RANGE_INPUTS) delete defaultSearch[name];

        dateRangeSearch = JSON.parse(dateRangeSearch);
        for (const name of STAT_DATE_RANGE_INPUTS) {
            if(dateRangeSearch.hasOwnProperty(name)) {
                const date = moment(dateRangeSearch[name], "YYYY-MM-DD", true);
                if(date.isValid()) defaultSearch[name] = date.format("L");
            }
        }
    }

    let webPageId = null;
    let webPageText = null;

    let searchEngineId = null;
    let searchEngineText = null;

    if (defaultSearch != null) {
        for (const property in defaultSearch) {
            var value = defaultSearch[property];
            if (property == "#rootDir") {
                //console.log("Setting rootDir, value=", value);
                var savedDomain = defaultSearch[property+"-domain"];
                var domain = $("#header\\.currentDomain").val();
                if (typeof savedDomain != "undefined" && savedDomain != domain) value = "-1";

                var $property = $(property);
                $property.val(value);

                var text = defaultSearch[property+"-text"];
                $property.attr("data-text", text);

                //console.log("get rootDir=", $property[0].outerHTML, "prop=", $property, "text=", text);
            }
            if (property == "#botFilterOut") {
                $("#botFilterOut").prop("checked", value);
            }

            if (property == "#searchUrl") {
                $("#searchUrl").val(value);
            }

            if(property == "#webPageSelect") {
                webPageId = value;
                webPageText = defaultSearch[property + "-text"];
            }

            if(property == "#searchEngineSelect") {
                searchEngineId = value;
                searchEngineText = defaultSearch[property + "-text"];
            }
        }

        if($("#webPageSelect").length) {
            if(webPageId != null && webPageText != null) {
                //Get object, select
                let webPageSelect = document.getElementById('webPageSelect');
                //Add new options
                webPageSelect.add(new Option(webPageText, webPageId));
                //Select value
                $("#webPageSelect").val(webPageId);
                //Refresh object
                $("#webPageSelect").selectpicker('refresh');
            }
        }

        if($("#searchEngineSelect").length) {
            if(searchEngineId != null && searchEngineText != null) {
                //Get object, select
                let searchEngineSelect = document.getElementById('searchEngineSelect');
                //Add new options
                searchEngineSelect.add(new Option(searchEngineText, searchEngineId));
                //Select value
                $("#searchEngineSelect").val(searchEngineId);
                //Refresh object
                $("#searchEngineSelect").selectpicker('refresh');
            }
        }

    }

    return defaultSearch;
}

/**
 * Prepare array of object used as input for line charts. Every  created object in array id combination of value we want show (from data)
 * and text (translated key if valid). Text used for naming series can be undefined (if input translate key was "" or undefined).
 * !! Length of both array must be same 1:1, or undefined will be returned.
 * @param {string} yAxeNames array of values from data object we want show
 * @param {string} nameToShowKey array of translate texts, used to name series (can be undefined)
 * @returns Array of objects
 */
export function getLineChartYAxeNameObjs(yAxeNames, nameToShowKey) {
    if(yAxeNames.length != nameToShowKey.length) {
        console.log("Number of input yAxeNames and nameToShows is not same !");
        return undefined;
    }

    var array = [];
    for(let i = 0; i < yAxeNames.length; i++)
        array[array.length] = getLineChartYAxeNameObj(yAxeNames[i], nameToShowKey[i]);

    return array;
}

function getLineChartYAxeNameObj(yAxeName, nameToShowKey) {
    let nameToShow = undefined;
    if(nameToShowKey !== undefined && nameToShowKey.length > 0) nameToShow = WJ.translate(nameToShowKey);
    return {
        yAxeName: yAxeName,
        nameToShow: nameToShow
    }
}

/**
 * Convert set data into LineChart format data.
 * !! Provided data (dataToConvert) must have format "Map<String, List<T>>" and T class must contain date field "dayDate", used for data SORT.
 * Output is Map of converted data where key's are same (as in set Map dataToConvert) and value is array of objects.
 * @param {Map<String, List<T>>} dataToConvert data we want to cnovert into LineChart data
 */
export function convertDataForLineChart(dataToConvert) {
    let convertedDataMap = new Map();
    let keys = Object.keys(dataToConvert);
    for(var key of keys) {
        convertedDataMap.set(key, dataToConvert[key]);
    }
    sortData(convertedDataMap);
    return convertedDataMap;
}

//Sort converted data using compare fn
export function sortData(convertedDataMap) {
    for (const [key, value] of convertedDataMap.entries())
        value.sort( compare );
    return 0;
}

//Sort by dayDate (date value (field) in object)
function compare(a, b) {
    if (a.dayDate < b.dayDate) return -1;
    if (a.dayDate > b.dayDate) return 1;
    return 0;
}

/**
 * From chart data compute step between values. Bz that step return DateAxisInterval with configuration params for date axe.
 *
 * @param {Map<String, List<T>>} chartData, basic chart data from chart form
 * @param {String} dateValueName, name of param that represent date value in object (mostly 'dayDate')
 * @returns Object DateAxisInterval with date axe config params 'timeUnit' & 'count'
 */
async function computeAxeInterval(chartData, dateValueName) {
    var second = 1000;
    var minute = 60 * second;
    var hour = 60 * minute;
    var day = 24 * hour;
    var week = 7 * day;
    var month = 4* week;

    for (const [dataSetName, dataSetData] of chartData.entries()) {
        if(dataSetData.length >= 2) {
            var stepA = dataSetData[0][dateValueName];
            var stepB = dataSetData[1][dateValueName];
            var diff = stepB - stepA;

            if(diff < minute) return new DateAxisInterval(DateType.Seconds, Math.round(diff / second));

            if(diff < hour) return new DateAxisInterval(DateType.Minutes, Math.round(diff / minute));

            if(diff < day) return new DateAxisInterval(DateType.Hours, Math.round(diff / hour));

            if(diff < week) return new DateAxisInterval(DateType.Days, Math.round(diff / day));

            if(diff < month) return new DateAxisInterval(DateType.Weeks, Math.round(diff / week));

            return new DateAxisInterval(DateType.Months, Math.round(diff / month));
        }
    }
    //Default value
    return new DateAxisInterval(DateType.Days, 1);
}

/**
 * By the type of input chartForm create new chart of that type.
 *
 * In this fn create root, set themes and call the right fn to create specific type of chart.
 *
 * @param {*} chartForm one of the ChartForm objects, LineChartForm / PieChartForm / BarChartForm
 * @param {Bolean} update only in the case of True - the header wont be added to chart div
 */
export async function createAmchart(chartForm, update) {
    if(chartForm.isCustomChart === true) {
        await _createCustomChart(chartForm, update);
        return;
    }

    //Create chart root
    var root = am5.Root.new(chartForm.chartDivId);

    //Set locale file base on selected language
    //Locale file will affect days/months names and other date related stuff like AM/PM format etc.
    let selectedLng = window.userLng;
    if(selectedLng == undefined || selectedLng == null || selectedLng.length < 1) selectedLng = "sk";

    if("cs" === selectedLng) root.locale = window.am5locales_cs_CZ;
    else if("en" === selectedLng) root.locale = window.am5locales_en_US;
    else if("de" === selectedLng) root.locale = window.am5locales_de_DE;
    else root.locale = window.am5locales_sk_SK;

    //Hide amcharts logo
    if (window.am5.registry.licenses.length>0) root._logo.dispose();

    //Set themes
    root.setThemes([
        am5themes_Animated.new(root),
        WebjetTheme.new(root)
    ]);

    if(update === true) {
        //We need to remove previous header in order too push new ONE -> if we want update chart title
        let previousHeader = $('#' + chartForm.chartDivId).prev(".amchart-header");
        if(previousHeader != undefined && previousHeader != null && previousHeader.length > 0) previousHeader.remove();
    }

    addChartTitle(chartForm);

    //By the type of input ChartForm create chart of that type
    if(chartForm instanceof BarChartForm) {
        //BAR type chart
        createBarChart(root, chartForm);
    } else if(chartForm instanceof PieChartForm) {
        //PIE type chart
        createPieChart(root, chartForm);
    } else if(chartForm instanceof LineChartForm) {
        //LINE type chart
        createLineChart(root, chartForm);
    } else if(chartForm instanceof DoublePieChartForm) {
        createDoublePieChart(root, chartForm);
    } else if(chartForm instanceof WordCloudChartForm) {
        crateWordCloudChart(root, chartForm);
    } else if(chartForm instanceof TreeChartForm) {
        createTreeChart(root, chartForm);
    }
}

function removeQuotes(str) {
    if(str == undefined || str == null) return "";

    if (str.startsWith('"')) {
        str = str.slice(1);
    }

    if (str.endsWith('"')) {
        str = str.slice(0, -1);
    }

  return str;
}

function addChartTitle(chartForm) {
    chartForm.chartTitle = removeQuotes(chartForm.chartTitle);

    const chartElement = document.getElementById(chartForm.chartDivId);
    if(chartElement == null) return;

    const chartHeader = document.createElement("h6");
    chartHeader.className = "amchart-header";
    chartHeader.textContent = chartForm.chartTitle;
    chartElement.before(chartHeader);
}

async function _createCustomChart(chartForm, update) {
    addChartTitle(chartForm);

    if(chartForm instanceof TableChartForm) {
        createTableChart(chartForm);
    }
}

/**
 * Create LINE type chart and set all setting around chart. The created chart is set in LineChartForm.chart param.
 *
 * @param {am5.Root} root
 * @param {LineChartForm} chartForm
 */
async function createLineChart(root, chartForm) {
    //Create chart instance
    var chart = root.container.children.push(
        am5xy.XYChart.new(root, {
            panX: false,
            panY: false,
            wheelX: "none",
            wheelY: "none",
            height: chartForm.chartData.size > 8 ? am5.percent(90) : am5.percent(95)
        })
    );

    chart.set("colors", am5.ColorSet.new(root, { colors: getColorScheme(chartForm.colorScheme) }));

    //!! set created chart into LineChartForm.chart
    chartForm.chart = chart;

    // Create X axes depending on type of input
    var xAxis;
    if(chartForm.dateType === DateType.Day_1) {
        //Day_1 is special type where xAxe isnt date type axe but value type axe in range from 0-23 (like hours in one day)
        xAxis = chart.xAxes.push(
            am5xy.ValueAxis.new(root, {
                min: 0,
                max: 23,
                strictMinMax: true,
                renderer: am5xy.AxisRendererX.new(root, {})
            })
        );
    } else {
        //All other DateType's are represented as date type axe
        var chartTimeUnit;
        var chartCount;
        if(chartForm.dateType === DateType.Auto) {
            //Auto type means we need compute timeUnit and count (granuality) for this chart
            var axeInterval = await computeAxeInterval(chartForm.chartData, chartForm.xAxeName);
            chartTimeUnit = axeInterval.timeUnit;
            chartCount = axeInterval.count;
        } else {
            //The chart timeUnit is set manualy by dateType value, count is default set as 1
            chartTimeUnit = chartForm.dateType;
            chartCount = 1;
        }

        //Create xAxe
        xAxis = chart.xAxes.push(am5xy.DateAxis.new(root, {
            maxDeviation: 0,
            baseInterval: {
                timeUnit: chartTimeUnit,
                count: chartCount
            },
            renderer: am5xy.AxisRendererX.new(root, {}),
            tooltip: am5.Tooltip.new(root, {})
        }));
    }

    //Create yAxe representing values in time
    var yAxis = chart.yAxes.push(
        am5xy.ValueAxis.new(root, {
            renderer: am5xy.AxisRendererY.new(root, {})
        })
    );

    xAxis.get("renderer").grid.template.setAll({
        stroke: am5.color(lineChart_strokeColor),
        strokeOpacity: 1
    });

    yAxis.get("renderer").grid.template.setAll({
        stroke: am5.color(lineChart_strokeColor),
        strokeOpacity: 1
    });

    //Loop through map of data. Every item in map is representing a different dataset
    //Maybe want show visits stat's on different pages, key param visit is same, but every page stat's are represented by different dataset
    for (const [dataSetName, dataSetData] of chartForm.chartData.entries()) {

        //Maybe we want show more than just one param, for example for one dataset of data we want to show params 'visit' / 'view' / 'count' at same time
        chartForm.yAxeNames.forEach(async yAxeNameObj => {

            //Combine dataSet name and series name (aka what param are we showing in chart) to create final series name
            //Mostly inportant in legend, so we can tell difference between series
            let seriesName = "";
            if(dataSetName === undefined || dataSetName.length < 1) {
                if(yAxeNameObj['nameToShow'] !== undefined && yAxeNameObj['nameToShow'].length > 0)
                    seriesName = yAxeNameObj['nameToShow'];
            } else {
                seriesName = dataSetName;
                if(yAxeNameObj['nameToShow'] !== undefined && yAxeNameObj['nameToShow'].length > 0)
                    seriesName += " - " + yAxeNameObj['nameToShow'];
            }

            // x axe name (param name that is representing this axe in object) -  for DateType Day_1 it's default "hour"
            var xAxeValue = chartForm.dateType === DateType.Day_1 ? "hour" : chartForm.xAxeName;

            //Create series
            var series = chart.series.push(am5xy.LineSeries.new(root, {
                name: seriesName,
                xAxis: xAxis,
                yAxis: yAxis,
                valueYField: yAxeNameObj['yAxeName'],
                valueXField: xAxeValue,
                legendValueText: "{valueY}"
            }));

            //Make line wider
            series.strokes.template.setAll({
                strokeWidth: 2
            });

            //Add tooltip
            var tooltip = createChartTooltip(root, {
                pointerOrientation: "horizontal",
                labelText: "{name}: [bold]{valueY}[/]",
                tooltipIntervalOffset: 0
            });
            tooltip.label.setAll({
                textAlign: "center",
                textValign: "middle"
            });
            series.set("tooltip", tooltip);

            if(chartForm.hideEmpty === true && chartForm.chartData.size > 8) {
                // keeps updates light
                series.set("snapTooltip", true);

                let zeroX = new Set();
                series.events.on("datavalidated", () => {
                    zeroX = new Set(
                        series.dataItems
                        .filter(di => (di.get("valueY") ?? 0) === 0)
                        .map(di => di.get("valueX"))
                    );
                });

                tooltip.adapters.add("visible", (visible, t) => {
                    const di = t.dataItem;
                    if (!di) return false;
                    return !zeroX.has(di.get("valueX")); // hide if in zero set
                });
            }

            series.adapters.add("legendLabelText", (text, target) => {
                let legendText = seriesName;

                if(chartForm.legendTransformationFn != null) {
                    legendText = chartForm.legendTransformationFn(seriesName);
                }

                return trimLegendText(legendText);
            });

            //Add data to series
            series.data.setAll(dataSetData);

            //Make stuff animate on load
            series.appear();
        });
    }

    // Add cursor - with both X/Y lines visible
    var cursor = chart.set("cursor",
        am5xy.XYCursor.new(root, {
            behavior: "zoomX"
        })
    );
    cursor.lineY.set("visible", true);
    cursor.lineX.set("visible", true);

    // Add X scrollbar
    let scrollbarX = am5.Scrollbar.new(root, {
        orientation: "horizontal",
    });
    chart.set("scrollbarX", scrollbarX);

    // Add Y scrollbar
    let scrollbarY = am5.Scrollbar.new(root, {
        orientation: "vertical"
    });
    chart.set("scrollbarY", scrollbarY);

    const legendWrapper = chart.children.push(
        am5.Container.new(root, {
            width: am5.percent(100),
            height: 60,
            maskContent: true, // clip overflowing items so scrollbar works
            layout: root.verticalLayout,
            y: am5.percent(101)
        })
    );

    // Add a vertical scrollbar to the wrapper
    legendWrapper.set("verticalScrollbar", am5.Scrollbar.new(root, {
        orientation: "vertical"
    }));

    // Add legend
    var legend = legendWrapper.children.push(am5.Legend.new(root, {
        layout: root.gridLayout,
        useDefaultMarker: true,
        centerX: am5.p50,
        x: am5.p50
    }));

    //So legend wont show actual value when we point on graph (for this purpose we have tooltip)
    legend.valueLabels.template.set("forceHidden", true);

    // When legend item container is hovered, dim all the series except the hovered one
    legend.itemContainers.template.events.on("pointerover", function(e) {
        var itemContainer = e.target;

        // As series list is data of a legend, dataContext is series
        var series = itemContainer.dataItem.dataContext;

        chart.series.each(function(chartSeries) {
            if (chartSeries != series) {
                chartSeries.strokes.template.setAll({
                    strokeOpacity: 0.25
                });
            } else {
                chartSeries.strokes.template.setAll({
                    strokeWidth: 3
                });
            }
        })
    })

    // When legend item container is unhovered, make all series as they are
    legend.itemContainers.template.events.on("pointerout", function(e) {
        var itemContainer = e.target;

        chart.series.each(function(chartSeries) {
          chartSeries.strokes.template.setAll({
            strokeOpacity: 1,
            strokeWidth: 2,
            stroke: chartSeries.get("fill")
          });
        });
    })

    // It's is important to set legend data after all the events are set on template, otherwise events won't be copied
    legend.data.setAll(chart.series.values);

    // Make stuff animate on load
    chart.appear(1000, 100);
}


/**
 * Create axes and series for a HORIZONTAL bar chart (categories on Y axe, values on X axe).
 * Returns object with { xAxis, yAxis, series }.
 *
 * @param {am5.Root} root
 * @param {am5xy.XYChart} chart
 * @param {BarChartForm} chartForm
 * @returns {{ xAxis, yAxis, series }}
 */
function createBarChartHorizontal(root, chart, chartForm) {
    //Define render specification (we need reverse render type)
    var yRenderer = am5xy.AxisRendererY.new(root, {
        minGridDistance: 30,
        inversed: true
    });
    yRenderer.grid.template.set("location", 1);

    //Create Y axe (categories)
    var yAxis = chart.yAxes.push(
        am5xy.CategoryAxis.new(root, {
            maxDeviation: 0,
            categoryField: chartForm.yAxeName,
            renderer: yRenderer
        })
    );

    //Create X axe (values)
    var xAxis = chart.xAxes.push(
        am5xy.ValueAxis.new(root, {
            maxDeviation: 0,
            min: 0,
            extraMax: 0.1,
            renderer: am5xy.AxisRendererX.new(root, {
                strokeOpacity: 0.1
            })
        })
    );

    //Create series
    var series = chart.series.push(am5xy.ColumnSeries.new(root, {
        xAxis: xAxis,
        yAxis: yAxis,
        valueXField: chartForm.xAxeName,
        categoryYField: chartForm.yAxeName
    }));

    //Apply horizontal column styling (rounded right side)
    series.columns.template.setAll({
        cornerRadiusTR: 5,
        cornerRadiusBR: 5,
        strokeOpacity: 0
    });

    //Trim long category labels on Y axe
    if (chartForm.categoryLabelField) yRenderer.labels.template.setAll({ populateText: false, ignoreFormatting: true });
    yRenderer.labels.template.adapters.add("text", function(text, target) {
        const dataItem = target._dataItem;
        if(dataItem) {
            let originalCategory = dataItem?.dataContext[chartForm.categoryLabelField ?? chartForm.yAxeName];
            let newCategory = trimLegendText(originalCategory);
            return newCategory;
        }

        return text;
    });
    //Set data in category axe (required for BAR charts)
    yAxis.data.setAll(chartForm.chartData);

    return { xAxis, yAxis, series };
}

/**
 * Create axes and series for a VERTICAL bar chart (categories on X axe, values on Y axe).
 * Returns object with { xAxis, yAxis, series }.
 *
 * @param {am5.Root} root
 * @param {am5xy.XYChart} chart
 * @param {BarChartForm} chartForm
 * @returns {{ xAxis, yAxis, series }}
 */
function createBarChartVertical(root, chart, chartForm) {
    var xRenderer = am5xy.AxisRendererX.new(root, {
        minGridDistance: 30
    });

    //Create X axe (categories)
    var xAxis = chart.xAxes.push(
        am5xy.CategoryAxis.new(root, {
            maxDeviation: 0,
            categoryField: chartForm.yAxeName,
            renderer: xRenderer
        })
    );

    //Create Y axe (values)
    var yAxis = chart.yAxes.push(
        am5xy.ValueAxis.new(root, {
            maxDeviation: 0,
            min: 0,
            extraMax: 0.1,
            renderer: am5xy.AxisRendererY.new(root, {
                strokeOpacity: 0.1
            })
        })
    );

    //Create series
    var series = chart.series.push(am5xy.ColumnSeries.new(root, {
        xAxis: xAxis,
        yAxis: yAxis,
        valueYField: chartForm.xAxeName,
        categoryXField: chartForm.yAxeName
    }));

    //Apply vertical column styling (rounded top side)
    series.columns.template.setAll({
        cornerRadiusTL: 5,
        cornerRadiusTR: 5,
        strokeOpacity: 0
    });

    //Trim long category labels on X axe
    if (chartForm.categoryLabelField) xRenderer.labels.template.setAll({ populateText: false, ignoreFormatting: true });
    xRenderer.labels.template.adapters.add("text", function(text, target) {
        const dataItem = target._dataItem;
        if(dataItem) {
            let originalCategory = dataItem?.dataContext[chartForm.categoryLabelField ?? chartForm.yAxeName];
            let newCategory = trimLegendText(originalCategory);
            return newCategory;
        }

        return text;
    });

    //Set data in category axe (required for BAR charts)
    xAxis.data.setAll(chartForm.chartData);

    return { xAxis, yAxis, series };
}

/**
 * Set bar data and recalculate the color scale from the nonzero values.
 * Zero values remain in the chart without affecting the colors of visible bars.
 *
 * @param {am5xy.ColumnSeries} series bar series to update
 * @param {BarChartForm} chartForm chart configuration and current data
 */
function setBarChartData(series, chartForm) {
    if (chartForm.colorByValue) {
        const colors = getColorScheme(chartForm.colorScheme);
        const values = chartForm.chartData
            .map(item => item[chartForm.xAxeName])
            .filter(value => Number.isFinite(value) && value !== 0);
        const minValue = values.length > 0 ? Math.min(...values) : 0;
        const maxValue = values.length > 0 ? Math.max(...values) : 0;

        series.set("heatRules", ["fill", "stroke"].map(key => ({
            target: series.columns.template,
            dataField: chartForm.horizontal === false ? "valueY" : "valueX",
            key: key,
            min: colors[0],
            max: colors[colors.length - 1],
            minValue: minValue,
            maxValue: maxValue
        })));
    }

    series.data.setAll(chartForm.chartData);
}

/**
 * Create BAR type chart and set all setting around chart. The created chart is set in BarChartForm.chart param.
 * Supports horizontal (default) and vertical bar orientations via chartForm.horizontal flag.
 *
 * @param {am5.Root} root
 * @param {BarChartForm} chartForm
 */
async function createBarChart(root, chartForm) {
    //Create chart instance
    var chart = root.container.children.push(
        am5xy.XYChart.new(root, {
            panX: false,
            panY: false,
            wheelX: "none",
            wheelY: "none"
        }
    ));

    // SET COLORS
    chart.set("colors",
        window.am5.ColorSet.new(root, {
            colors: getColorScheme(chartForm.colorScheme)
        })
    );

    //!! set created chart into BarChartForm.chart
    chartForm.chart = chart;

    //Normalize orientation flag (default is horizontal)
    var isHorizontal = chartForm.horizontal !== false;

    //Create axes and series based on orientation
    var barConfig;
    if (isHorizontal) {
        barConfig = createBarChartHorizontal(root, chart, chartForm);
    } else {
        barConfig = createBarChartVertical(root, chart, chartForm);
    }

    // Change grid line color
    barConfig.xAxis.get("renderer").grid.template.setAll({
        stroke: am5.color(barChart_strokeColor),
        strokeOpacity: 1
    });

    barConfig.yAxis.get("renderer").grid.template.setAll({
        stroke: am5.color(barChart_strokeColor),
        strokeOpacity: 1
    });

    var series = barConfig.series;

    //Create tooltip
    var tooltip = createChartTooltip(root, {
        labelAriaLabel: chartForm.tooltipAriaLabel,
        labelText: "{" + (chartForm.categoryLabelField ?? chartForm.yAxeName) + "}: {" + chartForm.xAxeName + "}"
    })
    tooltip.label.setAll({
        textAlign: "center",
        textValign: "middle"
    });
    series.set("tooltip", tooltip);

    if (!chartForm.colorByValue) {
        // Make each column to be of a different color
        series.columns.template.adapters.add("fill", function(fill, target) {
            return chart.get("colors").getIndex(series.columns.indexOf(target));
        });
        series.columns.template.adapters.add("stroke", function(stroke, target) {
            return chart.get("colors").getIndex(series.columns.indexOf(target));
        });
    }

    setBarChartData(series, chartForm);

    //Add cursor
    var cursor = chart.set("cursor", am5xy.XYCursor.new(root, {}));
    cursor.lineY.set("visible", false);
    cursor.lineX.set("visible", false);
    chart.set("cursor", cursor);

    // Make stuff animate on load
    series.appear(1000);
    chart.appear(1000, 100)
}

/**
 * Create PIE type chart and set all setting around chart. The created chart is set in PieChartForm.chart param.
 *
 * @param {am5.Root} root
 * @param {PieChartForm} chartForm
 */
async function createPieChart(root, chartForm) {
    //Create chart instance
    var chart = null;

    chart = root.container.children.push(
        am5percent.PieChart.new(root, {
            innerRadius: chartForm.innerRadius > 0 ? am5.percent(chartForm.innerRadius) : null,
            layout: chartForm.leftLegendPosition === true ? root.horizontalLayout : root.verticalLayout
        })
    );

    //!! set created chart into PieChartForm.chart
    chartForm.chart = chart;

    let legendValueText = "[bold]{valuePercentTotal.formatNumber('0.0')}%[/]";
    if(chartForm.legendValueText !== null && chartForm.legendValueText !== undefined) legendValueText = chartForm.legendValueText;

    //Create series
    var series = chart.series.push(
        am5percent.PieSeries.new(root, {
            valueField: chartForm.yAxeName,
            categoryField: chartForm.xAxeName,
            legendLabelText: "{category}",
            legendValueText: legendValueText //Format legend
        })
    );

    series.set("colors", am5.ColorSet.new(root, { colors: getColorScheme(chartForm.colorScheme) }));

    //Format labels
    series.labels.template.set("text", "{category}: [bold]{valuePercentTotal.formatNumber('0.0')}%[/]");

    series.labels.template.adapters.add("text", (text, target) => {
        const dataItem = target._dataItem;
        if (dataItem) {
            let newCategory = dataItem?.dataContext[chartForm.xAxeName];
            if(chartForm.labelTransformationFn != null && chartForm.labelTransformationFn != undefined) { newCategory = chartForm.labelTransformationFn(newCategory); }
            return text.replace("{category}", trimLegendText(newCategory));
        }
        return text;
    });

    //We are setting data in series only if data length is more than 0, or error occur
    if(chartForm.chartData != undefined && chartForm.chartData.length > 0)
        series.data.setAll(chartForm.chartData);

    //Create legend
    var legend;
    if(chartForm.leftLegendPosition === true) {
        legend = chart.children.unshift(am5.Legend.new(root, {
            centerY: am5.percent(50),
            y: am5.percent(50),
            x: 15,
            layout: root.verticalLayout
        }));

        // set width and max width of labels
        legend.labels.template.setAll({
            maxWidth: 140,
            width: 140,
            oversizedBehavior: "wrap"
        });
    } else {
        legend = chart.children.push(am5.Legend.new(root, {
            centerX: am5.percent(50),
            x: am5.percent(50),
            layout: root.gridLayout
        }));
    }

    legend.labels.template.adapters.add("text", (text, target) => {
        const dataItem = target._dataItem;
        if(dataItem) {
            let newCategory = dataItem?.dataContext[chartForm.xAxeName];
            return text.replace("{category}", trimLegendText(newCategory));
        }

        return text
    });

    legend.data.setAll(series.dataItems);


    //!! Set ticks color
    //If you dont know (like me), TICKS are that stupid lines that connect pie slices with label
    series.ticks.template.setAll({
        fill: am5.color(lightTheme_pieChart_tickColor),
        fillOpacity: 1,
        opacity: 1,
        stroke: am5.color(lightTheme_pieChart_tickColor),
        strokeOpacity: 1,
        //strokeWidth: 1.5
    });

    //
    setPieSumLabel(chartForm);

    //Create and format tooltip
    var tooltip = createChartTooltip(root, {
        labelAriaLabel: chartForm.tooltipAriaLabel,
        labelText: "{valuePercentTotal.formatNumber('#.#')}% ({" + chartForm.yAxeName + "})"
    });
    series.set("tooltip", tooltip);

    //!! PieChartFrom is specific in way, that store Legend instance
    //Its must because if we change PIE chart data, Legend will not update itself, we must do it manually, so we need Legend instance
    chartForm.chartLegend = legend;
}

/**
 * Create DOUBLE PIE type chart and set all setting around chart. The created chart is set in DoublePieChartForm.chart param.
 *
 * @param {am5.Root} root
 * @param {DoublePieChartForm} chartForm
 */
async function createDoublePieChart(root, chartForm) {
    //Create chart instance
    var chart = root.container.children.push(
        am5percent.PieChart.new(root, {
            innerRadius: am5.percent(50),
            layout: root.verticalLayout
        })
    );

    //!! set created chart into PieChartForm.chart
    chartForm.chart = chart;

    //Create series
    /* INNER series must be crated before OUTER series, or they switch places */
    var series_inner = chart.series.push(
        am5percent.PieSeries.new(root, {
            valueField: chartForm.yAxeName_inner,
            categoryField: chartForm.xAxeName,
            legendLabelText: "{category}",
            legendValueText: "[bold]{valuePercentTotal.formatNumber('0.0')}%[/]" //Format legend
        })
    );

    series_inner.set("colors", am5.ColorSet.new(root, { colors: getColorScheme(chartForm.colorScheme) }));

    var series_outer = chart.series.push(
        am5percent.PieSeries.new(root, {
            valueField: chartForm.yAxeName_outer,
            categoryField: chartForm.xAxeName,
            legendLabelText: "{category}",
            legendValueText: "[bold]{valuePercentTotal.formatNumber('0.0')}%[/]" //Format legend
        })
    );

    series_outer.set("colors", am5.ColorSet.new(root, { colors: getColorScheme(chartForm.colorScheme) }));

    //set chart slices (parts)
    series_inner.slices.template.setAll({
        strokeWidth: 3,
        stroke: am5.color("#ffffff")
    });

    series_outer.slices.template.setAll({
        strokeWidth: 3,
        stroke: am5.color("#ffffff")
    });

    //
    setPieSumLabel(chartForm)

    //Format labels
    series_inner.labels.template.set("text", "{category}: [bold]{valuePercentTotal.formatNumber('0.0')}%[/]");
    series_outer.labels.template.set("text", "{category}: [bold]{valuePercentTotal.formatNumber('0.0')}%[/]");

    //We are setting data in series only if data length is more than 0, or error occur
    if(chartForm.chartData != undefined && chartForm.chartData.length > 0) {
        series_inner.data.setAll(chartForm.chartData);
        series_outer.data.setAll(chartForm.chartData);
    }

    //!! Set ticks color
    //If you dont know (like me), TICKS are that stupid lines that connect pie slice with label
    series_outer.ticks.template.setAll({
        fill: am5.color(lightTheme_pieChart_tickColor),
        fillOpacity: 1,
        opacity: 1,
        stroke: am5.color(lightTheme_pieChart_tickColor),
        strokeOpacity: 1
    })

    series_inner.ticks.template.setAll({ forceHidden: true });
    series_inner.labels.template.setAll({ forceHidden: true });

    //Create and format tooltip's
    var tooltip_inner = createChartTooltip(root, {
        labelAriaLabel: chartForm.tooltipAriaLabel,
        labelText: "{" + chartForm.xAxeName + "}: {valuePercentTotal.formatNumber('#.#')}% ({" + chartForm.yAxeName_inner + "})"
    })
    series_inner.set("tooltip", tooltip_inner);

    var tooltip_outer = createChartTooltip(root, {
        labelAriaLabel: chartForm.tooltipAriaLabel,
        labelText: "{" + chartForm.xAxeName + "}: {valuePercentTotal.formatNumber('#.#')}% ({" + chartForm.yAxeName_outer + "})"
    })
    series_outer.set("tooltip", tooltip_outer);
}

/**
 * Set SUM label inside PIE chart. This label is set in the center of chart and show sum of values in chart.
 * In case of DoublePieChartForm, you can decide if you want to show sum of inner or outer series via chartForm.labelSeries param (inner/outer).
 * @param {PieChartForm} chartForm
 * @param {DoublePieChartForm} chartForm
 * @returns
 */
function setPieSumLabel(chartForm) {

    //Series that value we want to SUM
    let valueSeries;
    //Most inner series to compute max radius
    let innerSeries;

    if(chartForm instanceof DoublePieChartForm) {
        if("inner" == chartForm.labelSeries) {
            innerSeries = chartForm.chart.series.values[0];
            valueSeries = innerSeries;
        } else if("outer" == chartForm.labelSeries) {
            innerSeries = chartForm.chart.series.values[0];
            valueSeries = chartForm.chart.series.values[1];
        } else {
            //WRONG VALUE
            return;
        }
    } else if(chartForm instanceof PieChartForm) {
        //Classic PieChartForm have only one series
        innerSeries = chartForm.chart.series.values[0];
        valueSeries = innerSeries;
    } else {
        //This chart type is not supported for this action
        return;
    }

    //Key MUST be set
    if(chartForm.labelKey == undefined || chartForm.labelKey == null || chartForm.labelKey.length < 1) return;

    var label = valueSeries.children.push(am5.Label.new(chartForm.chart.root, {
        text: "[fontSize: 20px; #999]" + WJ.translate(chartForm.labelKey) + "[/]\n{valueSum.formatNumber()}",
        textAlign: "center",
        centerX: am5.p50,
        centerY: am5.p50,
        fontSize: 40,
        fontWeight: "500",
        populateText: true,
        fill: am5.color(lightTheme_labelColor),
        oversizedBehavior: "fit"
    }));

    let innerRadius = innerSeries._privateSettings.radius;
    innerSeries.onPrivate("radius", function(radius) {
        if(innerRadius != undefined) radius = innerRadius;
        if(radius > 1) { label.set("maxWidth", radius * 1.4); }
    });

    if(innerRadius != undefined && innerRadius > 1) { label.set("maxWidth", innerRadius * 1.4); }
}

/**
 * Remove old SUM label from PIE chart and set new one.
 *
 * @param {PieChartForm} chartForm
 * @param {DoublePieChartForm} chartForm
 * @returns
 */
function updatePieSumLabels(chartForm) {
    //MUST be PIE chart
    if(chartForm instanceof PieChartForm == false && chartForm instanceof DoublePieChartForm == false) return;

    chartForm.chart.series.values.forEach(series => {
        series.children._values.forEach(element => {
            if(element instanceof am5.Label) {
                //Remove old label
                element.dispose();
                //Set new label
                setPieSumLabel(chartForm);
            }
        });
    });
}

/**
 * Destroy chart in entered chart div.
 * @param {*} chartForm
 */
export async function destroyChart(chartForm) {
    if(chartForm.isCustomChart === true) {
        // This is not amchart
        await _destroyCustomChart(chartForm);
    } else {
        // Remove amchart root
        am5.array.each(am5.registry.rootElements, function(root) {
            if (root && root.dom && root.dom.id == chartForm.chartDivId) {
                root.dispose();
            }
        });
    }
}

async function _destroyCustomChart(chartForm) {
    if(chartForm instanceof TableChartForm) {
        const tableDiv = document.getElementById(chartForm.chartDivId);
        tableDiv.innerHTML = "";
    }
}

/**
 * Update chart set in entered ChartForm. The chart data must be already updated in this ChartForm object.
 *
 * @param {*} chartForm one of the ChartForm objects, LineChartForm / PieChartForm / BarChartForm
 */
export async function updateChart(chartForm) {
    if(chartForm instanceof BarChartForm) {
        //BAR chart dont need remove series, just set new data to series
        //our bar chart always support only 1 series
        setBarChartData(chartForm.chart.series.values[0], chartForm);

        //!! its also MUST to set new data into CategoryAxis
        const categoryAxis = chartForm.horizontal === false ? chartForm.chart.xAxes.values[0] : chartForm.chart.yAxes.values[0];
        categoryAxis.data.setAll(chartForm.chartData);
    } else if(chartForm instanceof PieChartForm) {
        updatePieSumLabels(chartForm);

        //PIE chart dont need remove series, just set new data to series
        //this type of charts cant have more series
        chartForm.chart.series.values[0].data.setAll(chartForm.chartData);

        //!! its also MUST to set new data into Legend
        chartForm.chartLegend.data.setAll(chartForm.chart.series.values[0].dataItems);
    } else if(chartForm instanceof LineChartForm) {
        //Find our root element (in case of line chart, we need to dispose chart and generate new one)
        am5.array.each(am5.registry.rootElements, function(root) {
            if (root.dom.id == chartForm.chartDivId) {
                //remove created root element
                root.dispose();

                //Create new root with chart, update param in createAmchart is set as true, because chart div header is already generated
                createAmchart(chartForm, true);
            }
        });
    } else if(chartForm instanceof DoublePieChartForm) {
        updatePieSumLabels(chartForm);

        //DOUBLE PIE chart dont need remove series, just set new data to series
        //this type of charts MUST have exactly 2 series
        chartForm.chart.series.values[0].data.setAll(chartForm.chartData);
        chartForm.chart.series.values[1].data.setAll(chartForm.chartData);
    } else if(chartForm instanceof WordCloudChartForm) {
        // WordCloud chart dont need remove series, just set new data to series
        const wordCloudSeries = chartForm.chart.contents.children.getIndex(0);
        if (wordCloudSeries) {
            if (chartForm.mode === "word") {
                wordCloudSeries.set("text", chartForm.chartData);
            } else if (chartForm.mode === "line") {
                wordCloudSeries.data.setAll(chartForm.chartData);
            }
        }
    } else if(chartForm instanceof TreeChartForm) {
        let chartRoot;
        am5.array.each(am5.registry.rootElements, function(root) {
            if (root.dom.id == chartForm.chartDivId) chartRoot = root;
        });
        if (chartRoot != null) chartRoot.dispose();
        await createAmchart(chartForm, true);
    } else if(chartForm instanceof TableChartForm) {
        const tableDiv = document.getElementById(chartForm.chartDivId);
        if(tableDiv) tableDiv.innerHTML = "";
        createTableChart(chartForm);
    }
}

/**
 * Support fn to generate data for actual data - monitoring server specific type chart.
 * From actual daterTime generate 100 empty values with grid every 5 seconds to past.
 *
 * @param {String} type of monitoring server chart. It can be 'memoryAmchart' or 'cpuAmchart'
 * @returns return set of generated data
 */
function generateChartData(type) {
    var chartData = [];
    var firstDate = new Date();

    //Generate 100 emptz values with 5 sec grid
    if(type == "memoryAmchart") {
        for (var i = 1; i < 100; i++) {
            var newDate = new Date(firstDate);
            newDate.setSeconds(newDate.getSeconds() - (5 * i));

            //memoryAmchart contain 3 different series
            chartData.push({
                serverActualTime: newDate.getTime(),
                memFree: 0,
                memUsed: 0,
                memTotal: 0
            });
        }
    } else if(type == "cpuAmchart") {
        for (var i = 1; i < 100; i++) {
            var newDate = new Date(firstDate);
            newDate.setSeconds(newDate.getSeconds() - (5 * i));

            //cpuAmchart chart contain only 1 series
            chartData.push({
                serverActualTime: newDate.getTime(),
                cpuUsage: 0,
                cpuUsageProcess: 0
            });
        }
    }
    //data need to by reversed or chart will generate them in wrong way (from now to past)
    return chartData.reverse();
}

/**
 * Support fn to to add new live data in server-monitoring chart's + create animation to show
 * movemet from old value to new value in chart.
 *
 * @param {am5xy.LineSeries} allSeries all series of chart instance, to witch new data are inserted
 * @param {am5xy.DateAxis} xAxis x axis instance, to witch new date is inserted
 * @param {Object} data object with new live data
 * @param {String} type of monitoring server chart. It can be 'memoryAmchart' or 'cpuAmchart'
 */
export async function addData(allSeries, xAxis, data, type) {

    //Continue only if entered data object isnt undefined
    if(JSON.stringify(data) == undefined) {
        //console.log("Undefined data");
        return;
    }

    //Loop throu all series of chart
    allSeries.forEach(series => {
        //Get from series last item (soooo last set value and time when)
        var lastDataItem = series.dataItems[series.dataItems.length - 1];
        var lastValue = lastDataItem.get("valueY");
        var easing = am5.ease.linear;
        var newValue;
        var seriesName = series._settings.name;

        //Depending on chart type, set new object of values and new actual server time

        if(type == "memoryAmchart") {
            //Pick new value for series, depending on what series it is
            if(seriesName == WJ.translate("components.monitoring.used_memory.js"))
                newValue = Math.round(data.memFree / 1000000);
            else if(seriesName == WJ.translate("components.monitoring.free_memory.js"))
                newValue = Math.round(data.memUsed / 1000000);
            else if(seriesName == WJ.translate("components.monitoring.total_memory.js"))
                newValue = Math.round(data.memTotal / 1000000);

            //memoryAmchart chart has 3 param's = 3 series
            series.data.removeIndex(0);
            series.data.push({
                serverActualTime: data.serverActualTime,
                memFree: Math.round(data.memFree / 1000000),
                memUsed: Math.round(data.memUsed / 1000000),
                memTotal: Math.round(data.memTotal / 1000000)
            })
        } else if(type == "cpuAmchart") {
            if(seriesName == WJ.translate("components.monitoring.cpu_usage.js"))
                newValue = data.cpuUsage;
            else if(seriesName == WJ.translate("components.monitoring.process_usage.js"))
                newValue = data.cpuUsageProcess;

            //cpuAmchart chart has 2 param = 2 series
            series.data.removeIndex(0);
            series.data.push({
                serverActualTime: data.serverActualTime,
                cpuUsage: data.cpuUsage,
                cpuUsageProcess: data.cpuUsageProcess
            })
        }

        //New data item, from old value to new value
        var newDataItem = series.dataItems[series.dataItems.length - 1];
        newDataItem.animate({
            key: "valueYWorking",
            to: newValue,
            from: lastValue,
            duration: 600,
            easing: easing
        });

        //Create animation for this shit
        var animation = newDataItem.animate({
            key: "locationX",
            to: 0.5,
            from: -0.5,
            duration: 600
        });
        if (animation) { //Allso update tooltip
            var tooltip = xAxis.get("tooltip");
            if (tooltip && !tooltip.isHidden()) {
                animation.events.on("stopped", function () {
                    xAxis.updateTooltip();
                })
            }
        }
    });
}

/**
 * By given entered params generate into chart new series and set chart data into it.
 *
 * @param {String} seriesName
 * @param {am5xy.XYChart} chart
 * @param {am5.Root} root
 * @param {Object} data
 * @param {am5xy.DateAxis} xAxis
 * @param {am5xy.ValueAxis} yAxis
 * @param {String} yField
 * @param {String} type
 */
async function setSeries(seriesName, chart, root, data, xAxis, yAxis, yField, type) {
    //Create series
    var series = chart.series.push(
        am5xy.LineSeries.new(root, {
            name: WJ.translate(seriesName),
            xAxis: xAxis,
            yAxis: yAxis,
            valueYField: yField,
            valueXField: "serverActualTime", //It is hard set
            tooltip: am5.Tooltip.new(root, {
                pointerOrientation: "horizontal",
                labelText: "{valueY} " + (type == "memoryAmchart" ? "MB" : "%") //Changed label postfix depending on chart type
            })
        })
    );
    //Make line wider
    series.strokes.template.setAll({
        strokeWidth: 2
    });
    series.data.setAll(data);
}

/**
 * Creates live charts for the server monitoring web component.
 *
 * Support 2 tzpes of chart's.
 *
 * @param {*} rootName unique name for chart root element
 * @param {*} type of server monitoring chart. It can be 'memoryAmchart' or 'cpuAmchart'
 * @returns insance of created new chart
 */
export async function createServerMonitoringChart(rootName, type) {
    //Create root
    var root = am5.Root.new(rootName);
    //Hide amcharts5 logo
    if (window.am5.registry.licenses.length>0) root._logo.dispose();
    //Set themes
    root.setThemes([
        am5themes_Animated.new(root),
        WebjetTheme.new(root)
    ]);

    //Generate chart default data
    var data = generateChartData(type);

    // Create chart
    var chart = root.container.children.push(
        am5xy.XYChart.new(root, {
            panX: false,
            panY: false,
            wheelX: "none",
            wheelY: "none"
        }
    ));

    // Create X axe
    var xAxis = chart.xAxes.push(
        am5xy.DateAxis.new(root, {
            maxDeviation: 0.5,
            baseInterval: {
                timeUnit: "second",
                count: 5
            },
            renderer: am5xy.AxisRendererX.new(root, {
                minGridDistance: 50
            }),
            tooltip: am5.Tooltip.new(root, {})
        })
    );

    // Create Y axe
    var yAxis = chart.yAxes.push(
        am5xy.ValueAxis.new(root, {
            renderer: am5xy.AxisRendererY.new(root, {})
        })
    );

    if(type == "memoryAmchart") {
        // Add series
        setSeries("components.monitoring.used_memory.js", chart, root, data, xAxis, yAxis, "memFree", type);
        setSeries("components.monitoring.free_memory.js", chart, root, data, xAxis, yAxis, "memUsed", type);
        setSeries("components.monitoring.total_memory.js", chart, root, data, xAxis, yAxis, "memTotal", type);

        // Add legend
        var legend = chart.children.push(
            am5.Legend.new(root, {
                centerX: am5.percent(50),
                y: am5.percent(100),
                x: am5.percent(50),
                layout: root.horizontalLayout,
                useDefaultMarker: true
            })
        );
        // It's is important to set legend data after all the events are set on template, otherwise events won't be copied
        legend.data.setAll(chart.series.values);

    } else if(type == "cpuAmchart") {
        // Add series
        setSeries("components.monitoring.cpu_usage.js", chart, root, data, xAxis, yAxis, "cpuUsage", type);
        setSeries("components.monitoring.process_usage.js", chart, root, data, xAxis, yAxis, "cpuUsageProcess", type);

        // Add legend
        var legend = chart.children.push(
            am5.Legend.new(root, {
                centerX: am5.percent(50),
                y: am5.percent(100),
                x: am5.percent(50),
                layout: root.horizontalLayout,
                useDefaultMarker: true
            })
        );
        // It's is important to set legend data after all the events are set on template, otherwise events won't be copied
        legend.data.setAll(chart.series.values);
    }

    //Create cursor
    var cursor = chart.set("cursor",
        am5xy.XYCursor.new(root, {
            xAxis: xAxis,
            behavior: "zoomXY"
        }
    ));
    cursor.lineX.set("visible", true);
    cursor.lineY.set("visible", true);

    // Make stuff animate on load
    chart.appear(1000, 100);

    //Return created chart instance
    return chart;
}


/* SUPPORT LOGIC, like methods that work with ext filters etc. */

function isValidGroupId(id) {
    return Number.isSafeInteger(id) && (id > 0 || id === -1);
}

export async function initGroupIdSelect(treeUrl = "/admin/rest/groups/tree") {
    const inputs = document.querySelectorAll("input.webjet-dte-jstree, input.webjet-dte-jstree-alldomains");
    await Promise.all(Array.from(inputs, async input => {
        const requestedId = Number(input.value);
        const $input = $(input);
        $input.hide();
        let group;
        if (input.value !== "") {
            try {
                group = await $.ajax({url: treeUrl + "/defaultValue", data: {groupId: input.value}, dataType: "json"});
            } catch {
                // Leave the picker available for a new selection if the default cannot be loaded.
            }
        }

        const groupId = isValidGroupId(group?.groupId) ? group.groupId : null;
        let fullPath = "";
        if (groupId === -1) fullPath = input.dataset.textEmpty || input.dataset.text || "";
        else if (groupId !== null) {
            fullPath = group.groupName || group.fullPath || "";
            if (groupId === requestedId && group.fullPath && group.fullPath === input.dataset.text) {
                fullPath = group.fullPath;
            }
        }
        input.value = groupId ?? "";
        input.dataset.text = fullPath;
        $input.removeData("text");

        const mode = input.classList.contains("webjet-dte-jstree-alldomains") ? "dt-tree-groupid-alldomains-all" : "dt-tree-groupid-root";
        const component = createWebjetDteJsTree({
            inputElement: input,
            dataTable: { DATA: {} },
            mode,
            attributes: { "data-dt-field-dt-url": treeUrl },
            value: [{groupId, fullPath}]
        });
        $("<div>", {class: "webjet-component", id: "editorApp" + input.id}).insertAfter(input).append(component);
        $input.data("webjetComponent", component);
        if (groupId === null) {
            const message = WJ.translate("button.select");
            input.setCustomValidity(message);
            component.querySelector("input").placeholder = message;
            $input.on("change", function clearValidity() {
                if (isValidGroupId(Number(input.value))) {
                    input.setCustomValidity("");
                    $input.off("change", clearValidity);
                }
            });
        }
    }));
}

/** Restores the reporting filters and waits for an authorized default or the user's first selection. */
export async function initReportingFilter(requestedGroupId = null) {
    const criteria = getSearchCriteria();
    const input = document.getElementById("rootDir");
    if (requestedGroupId !== null && requestedGroupId !== input.value) {
        input.value = requestedGroupId;
        input.dataset.text = "";
    }
    if (!isValidGroupId(Number(input.value))) input.value = "";
    // DataTables reapplies defaultSearch on its first request. The picker owns the validated root.
    if (criteria) {
        delete criteria["#rootDir"];
        delete criteria["#rootDir-text"];
        delete criteria["#rootDir-domain"];
    }

    await initGroupIdSelect("/admin/rest/groups/tree/stat");
    if (input.value === "") {
        const saved = JSON.parse(window.sessionStorage.getItem(STAT_FILTER_STORAGE_KEY));
        if (saved) {
            // Keep "choose a folder" distinct from the default All on the next visit.
            saved["#rootDir"] = "";
            delete saved["#rootDir-text"];
            saved["#rootDir-domain"] = $("#header\\.currentDomain").val();
            window.sessionStorage.setItem(STAT_FILTER_STORAGE_KEY, JSON.stringify(saved));
        }
        WJ.hideLoader();
        await new Promise(resolve => {
            $(input).on("change", function onSelection() {
                if (!isValidGroupId(Number(input.value))) return;
                $(input).off("change", onSelection);
                resolve();
            });
        });
        // The regular change handler is registered only after the table is created.
        saveSearchCriteria("#pills-dateRange-tab");
        WJ.showLoader();
    }
    return criteria;
}

export function bindFilter(callback) {
    $("#rootDir").on("change", function() {
        let value = $("#rootDir").val();
        //console.log("value=", value);
        if (value == "")
        {
            window.lastSelect = $("#rootDir")[0];
            //WJ.openPopupDialog("/admin/grouptree.jsp", 300, 450);
            WJ.openIframeModal({
                url: "/admin/grouptree.jsp",
                width: 450,
                height: 350,
                closeButtonPosition: "close-button-over",
                buttonTitleKey: "button.cancel",
                okclick: function() {
                    //console.log("OK clicked");
                    WJ.closeIframeModal();
                }
            })
        } else {
            callback();
        }
    });

    $("#botFilterOut").on("change", function() {
        callback();
    });
}

/** Apply date, folder, page and engine changes through the same date filter on both reports. */
export function bindSearchEngineFilters(table, url, countsTable) {
    function pagesUrl() {
        return url + "/webPageSelect?rootDir=" + $("#rootDir").val();
    }

    function enginesUrl() {
        return url + "/searchEnginesSelect?" + $.param({
            dayDate: getDateRange(null),
            rootDir: $("#rootDir").val(),
            webPage: $("#webPageSelect").val()
        });
    }

    setWebPagesSelect(pagesUrl(), $("#webPageSelect").val());
    setSearchEnginesSelect(enginesUrl(), $("#searchEngineSelect").val());

    const filter = $("#" + table.DATA.id + "_extfilter");
    filter.on("change", "#rootDir, #searchEngineSelect, #webPageSelect", function() {
        filter.find(".dt-filtrujem-dayDate").trigger("click", [this.id]);
    });
    filter.on("click", ".dt-filtrujem-dayDate", async function(event, changed) {
        if (changed === "rootDir") $("#webPageSelect").val("-1");
        if (changed !== "searchEngineSelect") $("#searchEngineSelect").val("");
        saveSearchCriteria(table.DATA);
        WJ.showLoader();
        try {
            if (changed === "rootDir") await setWebPagesSelect(pagesUrl(), null);
            if (changed !== "searchEngineSelect") await setSearchEnginesSelect(enginesUrl(), null);
            table.ajax.reload();
            // Counts span every page and search engine, within the same period and folder.
            if (countsTable && (!changed || changed === "rootDir" || getDateRange(null) !== getAppliedDateRange(countsTable))) {
                countsTable.ajax.reload();
            }
        } catch (error) {
            WJ.notifyError(WJ.translate("datatables.error.title.js"), WJ.translate("datatables.error.network.js"));
        } finally {
            WJ.hideLoader();
        }
    });
}

/**
 *
 * @param {Array<String>} wantedColumns - name's of wanted columns to be returned
 * @param {Array<Object>} allColumns - dataTable columns
 * @return array of filtered columns
 */
export function filterColumns(wantedColumns, allColumns) {
    if(wantedColumns == undefined || wantedColumns == null) return [];
    if(allColumns == undefined || allColumns == null) return [];

    return allColumns.filter(column => wantedColumns.includes(column["name"]));
}

/**
 *
 * @param {Array<String>} unWanted - name's of unWanted columns to NOT be returned
 * @param {Array<Object>} allColumns - dataTable columns
 * @return array of filtered columns
 */
export function filterColumnsOut(unWanted, allColumns) {
    if(unWanted == undefined || unWanted == null) return [];
    if(allColumns == undefined || allColumns == null) return [];

    return allColumns.filter(column => !unWanted.includes(column["name"]));
}

/**
 * Get and set list of options, for searchEngines select. Auto select value.
 *
 * @param {String} dataUrl - url of endpoint where we obtain data for select
 * @param {*} valueToSelect - value that will be auto selected (if is in the list of obtained data)
 */
export async function setSearchEnginesSelect(dataUrl, valueToSelect) {
    await $.ajax({url: dataUrl, success: function(inputData) {
        let searchEngineSelect =  document.getElementById("searchEngineSelect");
        //Remove all options except the default one
        while(searchEngineSelect.options.length > 1)
            searchEngineSelect.remove(1);

        //Add new options
        let isInList = false;
        for(let i = 0; i < inputData.length; i++) {
            searchEngineSelect.add(new Option(inputData[i], inputData[i]));
            if(inputData[i] === valueToSelect) isInList = true;
        }

        //If valueToSelect is in list of valued, select it
        if(isInList) $("#searchEngineSelect").val(valueToSelect);

        //Refresh object
        $("#searchEngineSelect").selectpicker('refresh');
    }});
}

/**
 * Get and set list of options, for webPages select. Auto select value.
 *
 * @param {String} dataUrl - url of endpoint where we obtain data for select
 * @param {*} valueToSelect - value that will be auto selected (if is in the list of obtained data)
 */
export async function setWebPagesSelect(dataUrl, valueToSelect) {
    await $.ajax({url: dataUrl, success: function(mapOfDirs) {
        //Get object, select
        let webPageSelect = document.getElementById('webPageSelect');
        //Remove all options except the default one
        while(webPageSelect.options.length > 1)
            webPageSelect.remove(1);

        //Add new options
        let isInList = false;
        for (const [key, value] of Object.entries(mapOfDirs)) {
            webPageSelect.add(new Option(value, key));
            if(valueToSelect == key) isInList = true;
        }

        //If valueToSelect is in list of valued, select it
        if(isInList) $("#webPageSelect").val(valueToSelect);

        //Refresh object
        $("#webPageSelect").selectpicker('refresh');
    }});
}

//TODO: merge with setWebPagesSelect and setSearchEnginesSelect

/**
 * Get and set list of options, for select. Auto select value.
 *
 * @param {String} dataUrl - url of endpoint where we obtain data for select
 * @param {*} valueToSelect - value that will be auto selected (if is in the list of obtained data)
 */
export async function setSelect(dataUrl, valueToSelect, elementId, removeDefault = false) {
    await $.ajax({url: dataUrl, success: function(mapOfDirs) {
        //Get object, select
        let select = document.getElementById(elementId);
        //Remove all options except the default one
        while(select.options.length > 1)
        select.remove(1);

        if(removeDefault === true) select.remove(0);

        //Add new options
        let isArray = Array.isArray(valueToSelect);
        let isInList = false;
        for(let i = 0; i < mapOfDirs.length; i++) {
            select.add(new Option(mapOfDirs[i]['label'], mapOfDirs[i]['value']));
            if (isArray) {
                if (valueToSelect.length > 0 && valueToSelect.includes(mapOfDirs[i]['value'])) isInList = true;
            } else if(valueToSelect == mapOfDirs[i]['value']) isInList = true;
            else if(valueToSelect === null && i == 0) {
                // by default select first value
                valueToSelect = mapOfDirs[i]['value'];
                isInList = true;
            }
        }

        //If valueToSelect is in list of values, select it
        if(isInList) $("#" + elementId).val(valueToSelect);

        //Refresh object
        let $select = $("#" + elementId);
        if ($select.hasClass("no-picker")==false) $select.selectpicker('refresh');
    }});
}

/**
 * Return true if input value is valid String, that is not empty, else false.
 *
 * @param {any} value - value to check
 * @returns true/false
 */
function isStringParamValid(value) {
    //Must be type of string
    if(typeof value !== "string") return false;
    //Test of emptiness
    if(value === undefined || value === null || value === "") return false;
    //String is valied
    return true;
}

/**
 * Return true is input value is valid Number value (> 0, if cantBeNegative = true), else false.
 *
 * @param {any} value - value to check
 * @param {Boolean} cantBeNegative - true, control that value is > 0
 * @returns true/false
 */
function isNumberParamValid(value, cantBeNegative = true) {
    //Is value type of number ?
    if(typeof value !== "number") {
        //If type is NOT number but it's string, we can convert
        if(typeof value === "string")
            value = parseInt(value); //Do a convert
        else return false;
    }
    //Test of emptiness
    if(value === undefined || value === null || isNaN(value)) return false;
    //Check of negative value
    if(!cantBeNegative && value < 0) return false;
    //Number is valid
    return true;
}

/* TABLE CHART SECTION has nothing with amchart */

async function createTableChart(chartForm) {

    const table = document.createElement("table");
    table.classList.add("table");
    table.classList.add("amchart-table");

    if (typeof chartForm.headerNames != "undefined" && chartForm.headerNames != null) {
        //create thead section with title and count
        const thead = document.createElement("thead");
        const trHead = document.createElement("tr");
        chartForm.headerNames.forEach(paramName => {
            const th = document.createElement("th");
            th.innerHTML = paramName;
            trHead.appendChild(th);
        });
        thead.appendChild(trHead);
        table.appendChild(thead);
    }

    const tbody = document.createElement("tbody");
    chartForm.chartData.forEach(row => {
        const tr = document.createElement("tr");

        chartForm.paramsNames.forEach(async paramName => {
            tr.appendChild(await insertTableColumn(row, paramName));
        });

        tbody.appendChild(tr);
    });
    table.appendChild(tbody);

    const wrapper2 = document.createElement("div");
    wrapper2.classList.add("amchart-table-wrapper");
    wrapper2.appendChild(table);
    wrapper2.style.position = "relative";
    wrapper2.style.width = "100%";

    const chartContainer = document.getElementById(chartForm.chartDivId);
    if(chartContainer) {
        chartContainer.appendChild(wrapper2);
    }
}

async function insertTableColumn(rowData, paramName) {
    const td = document.createElement("td");
    td.innerHTML = rowData[paramName];
    return td;
}

function getColorScheme(selectedColorScheme) {
    let useColorScheme = [];

    if(selectedColorScheme === null || selectedColorScheme === undefined || selectedColorScheme.length === 0) {
        useColorScheme = [...set1, ...set3, ...set5];
    } else if("set1" === selectedColorScheme) {
        useColorScheme = set1;
    } else if("set2" === selectedColorScheme) {
        useColorScheme = set2;
    } else if("set3" === selectedColorScheme) {
        useColorScheme = set3;
    } else if("set4" === selectedColorScheme) {
        useColorScheme = set4;
    } else if("set5" === selectedColorScheme) {
        useColorScheme = set5;
    } else if("set_blue" === selectedColorScheme) {
        useColorScheme = setBlue;
    } else if("set_green" === selectedColorScheme) {
        useColorScheme = setGreen;
    } else if("set_red" === selectedColorScheme) {
        useColorScheme = setRed;
    } else if("set_yellow" === selectedColorScheme) {
        useColorScheme = setYellow;
    } else {
        console.warn("Selected color scheme is not valid, using default one.");
        useColorScheme = [...set1, ...set3, ...set5];
    }

    return useColorScheme.map(function(color) { return window.am5.color(color); });
}

function crateWordCloudChart(root, chartForm) {
    if(chartForm.mode === "line" && (!chartForm.xAxeName || !chartForm.yAxeName)) {
        console.warn("WordCloud chart cannot be generated, because xAxeName or yAxeName is missing.");
        return;
    } else if(chartForm.mode === "word" && typeof chartForm.chartData !== "string") {
        console.warn("WordCloud chart cannot be generated, because chartData is not a string.");
        return;
    }

    // Create chart instance
    var chart = root.container.children.push(
        am5.ZoomableContainer.new(root, {
            width: am5.p100,
            height: am5.p100,
            wheelable: false,
            pinchZoom: true
        })
    );

    // Set created chart into WordCloudChartForm.chart
    chartForm.chart = chart;

    // Add zoom tools for line mode - for now, zoom tools are not required
    // Leaving code here for future useage
    //     chart.children.push(am5.ZoomTools.new(root, {
    //         target: chart
    //     }));

    // Configure word cloud series based on mode
    var series = chart.contents.children.push(am5wc.WordCloud.new(root, {
        maxCount: 100,
        minWordLength: chartForm.mode === "line" ? 1 : 2,
        maxFontSize: am5.percent(35)
    }));

    // Set data based on mode
    if(chartForm.mode === "word") {
        series.set("text", chartForm.chartData);
    } else if(chartForm.mode === "line") {
        series.set("categoryField", chartForm.xAxeName);
        series.set("valueField", chartForm.yAxeName);
        series.data.setAll(chartForm.chartData);
    } else {
        console.warn("WordCloud chart cannot be generated, because mode is invalid:", chartForm.mode);
        return;
    }

    // Configure labels
    series.labels.template.setAll({
        paddingTop: 5,
        paddingBottom: 5,
        paddingLeft: 5,
        paddingRight: 5,
        fontFamily: "Courier New"
    });
}

const TREE_COMPACT_LAYOUT_THRESHOLD = 8;
const TREE_COMPACT_WIDTH_PERCENT = 45;
const TREE_COMPACT_ROW_HEIGHT = 20;
const TREE_COMPACT_VERTICAL_MARGIN = 80;
const TREE_COMPACT_MAX_HEIGHT = 800;
const TREE_PINCH_ZOOM_DELTA = 100;

function createTreeChart(root, chartForm) {
    const treeData = normalizeTreeChartData(chartForm.chartData);
    const layoutSlotCount = getTreeLayoutSlotCount(treeData, chartForm.childDataField);
    const compactLayout = layoutSlotCount > TREE_COMPACT_LAYOUT_THRESHOLD;
    const seriesWidth = compactLayout ? am5.percent(TREE_COMPACT_WIDTH_PERCENT) : am5.percent(75);
    const seriesHeight = compactLayout ? am5.percent(90) : am5.percent(75);
    const seriesPadding = compactLayout ? 20 : 40;
    const chartElement = document.getElementById(chartForm.chartDivId);
    const originalChartHeight = chartElement?.style.height ?? "";
    let appliedChartHeight = null;

    if (compactLayout) {
        const compactChartHeight = Math.min(
            layoutSlotCount * TREE_COMPACT_ROW_HEIGHT + TREE_COMPACT_VERTICAL_MARGIN,
            TREE_COMPACT_MAX_HEIGHT
        );
        if (chartElement != null && chartElement.clientHeight < compactChartHeight) {
            appliedChartHeight = compactChartHeight + "px";
            chartElement.style.height = appliedChartHeight;
            root.resize();
        }
    }

    const chart = root.container.children.push(
        am5.ZoomableContainer.new(root, {
            width: am5.p100,
            height: am5.p100,
            wheelable: false,
            pinchZoom: true
        })
    );
    addTreeChartTrackpadPinchZoom(chart);

    chartForm.chart = chart;
    chartForm.root = root;
    root.addDisposer(new am5.Disposer(() => {
        restoreTreeChart(chartForm, false);
        if (chartElement == null || appliedChartHeight == null || chartElement.style.height !== appliedChartHeight) return;
        chartElement.style.height = originalChartHeight;
        if (chartElement.style.length === 0) chartElement.removeAttribute("style");
    }));

    const treeTools = chart.children.push(am5.ZoomTools.new(root, {
        target: chart
    }));
    addTreeChartMaximizeButton(root, treeTools, chartForm);

    const series = chart.contents.children.push(
        am5hierarchy.Tree.new(root, {
            width: seriesWidth,
            height: seriesHeight,
            paddingTop: seriesPadding,
            paddingRight: seriesPadding,
            paddingBottom: seriesPadding,
            paddingLeft: seriesPadding,
            maskContent: false,
            centerX: am5.p50,
            centerY: am5.p50,
            x: am5.p50,
            y: am5.p50,
            singleBranchOnly: chartForm.singleBranchOnly,
            downDepth: chartForm.downDepth,
            initialDepth: chartForm.initialDepth,
            topDepth: chartForm.topDepth,
            valueField: chartForm.valueField,
            categoryField: chartForm.categoryField,
            childDataField: chartForm.childDataField,
            orientation: "horizontal",
            clustered: false,
            colors: am5.ColorSet.new(root, {
                colors: getColorScheme(chartForm.colorScheme)
            })
        })
    );

    chartForm.series = series;
    chartForm.compactLayout = compactLayout;

    const nodeRadius = compactLayout ? 8 : 34;
    series.circles.template.set("radius", nodeRadius);
    series.outerCircles.template.set("radius", nodeRadius);
    series.labels.template.setAll({
        fontSize: compactLayout ? 12 : 13,
        oversizedBehavior: compactLayout ? "truncate" : "none",
        breakWords: false,
        paddingTop: 0,
        paddingRight: 0,
        paddingBottom: 0,
        paddingLeft: 0,
        centerX: am5.p0,
        centerY: am5.p50,
        x: nodeRadius + 4,
        maxWidth: compactLayout ? 150 : 200,
        maxHeight: compactLayout ? 18 : 20,
        textAlign: "left",
        fill: am5.color(lightTheme_labelColor)
    });
    series.links.template.setAll({
        strokeWidth: 1.25,
        strokeOpacity: compactLayout ? 0.35 : 0.75
    });
    if (chartForm.labelText != null) {
        series.labels.template.set("text", chartForm.labelText);
    }
    series.nodes.template.setAll({
        draggable: false,
        tooltipText: chartForm.tooltipText
    });

    series.data.setAll(treeData);
    if (compactLayout) {
        chart.contents.on("scale", () => updateCompactTreeScale(chartForm));
    }
    if (series.dataItems.length > 0) {
        series.set("selectedDataItem", series.dataItems[0]);
    }
    if (compactLayout) {
        updateCompactTreeScale(chartForm);
    }

    series.appear(1000, 100);
    setTreeChartInitialView(chartForm);
}

function setTreeChartInitialView(chartForm) {
    chartForm.root.events.once("frameended", () => {
        if (chartForm.root.isDisposed()) return;
        if (!chartForm.compactLayout) {
            chartForm.series.labels.each(label => label.setAll({
                maxWidth: 200,
                maxHeight: 20,
                oversizedBehavior: "none"
            }));
        }
        chartForm.chart.contents.setAll({
            x: 0,
            y: 0,
            scale: 1
        });
        if (chartForm.compactLayout) {
            chartForm.chart.zoomToPoint({
                x: chartForm.root.dom.clientWidth / 2,
                y: chartForm.root.dom.clientHeight / 2
            }, 2);
        }
    });
}

const TREE_MAXIMIZE_ICON = "M -8 -2 L -8 -8 L -2 -8 M 2 -8 L 8 -8 L 8 -2 M 8 2 L 8 8 L 2 8 M -2 8 L -8 8 L -8 2";
const TREE_MINIMIZE_ICON = "M -8 -3 L -3 -3 L -3 -8 M 3 -8 L 3 -3 L 8 -3 M 8 3 L 3 3 L 3 8 M -3 8 L -3 3 L -8 3";
let maximizedTreeChartForm = null;

function addTreeChartMaximizeButton(root, treeTools, chartForm) {
    const maximizeIcon = am5.Graphics.new(root, {
        x: am5.p50,
        y: am5.p50,
        svgPath: TREE_MAXIMIZE_ICON,
        themeTags: ["maximize", "icon"]
    });

    const maximizeButton = treeTools.children.push(am5.Button.new(root, {
        width: 35,
        height: 35,
        icon: maximizeIcon,
        layout: undefined,
        themeTags: ["maximize"]
    }));

    chartForm.maximizeButton = maximizeButton;
    chartForm.maximizeIcon = maximizeIcon;
    setTreeChartMaximizeButtonState(chartForm, false);

    maximizeButton.events.on("click", () => {
        if (chartForm.isMaximized === true) {
            restoreTreeChart(chartForm);
        } else {
            maximizeTreeChart(chartForm);
        }
    });
}

function maximizeTreeChart(chartForm) {
    const chartElement = document.getElementById(chartForm.chartDivId);
    if (chartElement == null) return;

    if (maximizedTreeChartForm != null && maximizedTreeChartForm !== chartForm) {
        restoreTreeChart(maximizedTreeChartForm);
    }

    const chartHeader = chartElement.previousElementSibling?.classList.contains("amchart-header") === true
        ? chartElement.previousElementSibling
        : null;
    const overlay = document.createElement("div");

    Object.assign(overlay.style, {
        position: "fixed",
        inset: "0",
        zIndex: "2147483640",
        display: "flex",
        flexDirection: "column",
        boxSizing: "border-box",
        width: "100vw",
        height: "100vh",
        padding: "8px",
        backgroundColor: "#FFFFFF"
    });

    chartForm.originalChartParent = chartElement.parentNode;
    chartForm.originalChartNextSibling = chartElement.nextSibling;
    chartForm.chartHeader = chartHeader;
    chartForm.maximizeOverlay = overlay;
    chartForm.originalChartStyle = chartElement.getAttribute("style");
    chartForm.originalBodyOverflow = document.body.style.overflow;
    chartForm.originalDocumentOverflow = document.documentElement.style.overflow;
    chartForm.maximizeKeyHandler = event => {
        if (event.key === "Escape") restoreTreeChart(chartForm);
    };
    chartForm.maximizePageHideHandler = () => restoreTreeChart(chartForm);

    document.body.appendChild(overlay);
    if (chartHeader != null) overlay.appendChild(chartHeader);
    overlay.appendChild(chartElement);

    Object.assign(chartElement.style, {
        flex: "1 1 0",
        width: "100%",
        height: "auto",
        minHeight: "0",
        maxWidth: "none",
        maxHeight: "none",
        margin: "0",
        borderRadius: "0",
        backgroundColor: "#FFFFFF"
    });
    document.body.style.overflow = "hidden";
    document.documentElement.style.overflow = "hidden";
    document.addEventListener("keydown", chartForm.maximizeKeyHandler);
    window.addEventListener("pagehide", chartForm.maximizePageHideHandler);

    chartForm.isMaximized = true;
    maximizedTreeChartForm = chartForm;
    setTreeChartMaximizeButtonState(chartForm, true);
    resizeTreeChart(chartForm);
}

function restoreTreeChart(chartForm, updateChart = true) {
    if (chartForm.isMaximized !== true) return;

    const chartElement = document.getElementById(chartForm.chartDivId);
    const originalParent = chartForm.originalChartParent;
    const originalNextSibling = chartForm.originalChartNextSibling;
    if (chartElement != null && originalParent != null) {
        const referenceNode = originalNextSibling?.parentNode === originalParent
            ? originalNextSibling
            : null;
        if (chartForm.chartHeader != null) {
            originalParent.insertBefore(chartForm.chartHeader, referenceNode);
        }
        originalParent.insertBefore(chartElement, referenceNode);
    }

    if (chartElement != null) {
        if (chartForm.originalChartStyle == null) {
            chartElement.removeAttribute("style");
        } else {
            chartElement.setAttribute("style", chartForm.originalChartStyle);
        }
    }
    chartForm.maximizeOverlay?.remove();
    document.body.style.overflow = chartForm.originalBodyOverflow;
    document.documentElement.style.overflow = chartForm.originalDocumentOverflow;
    document.removeEventListener("keydown", chartForm.maximizeKeyHandler);
    window.removeEventListener("pagehide", chartForm.maximizePageHideHandler);

    chartForm.isMaximized = false;
    if (maximizedTreeChartForm === chartForm) maximizedTreeChartForm = null;

    if (updateChart === true) {
        setTreeChartMaximizeButtonState(chartForm, false);
        resizeTreeChart(chartForm);
    }

    chartForm.maximizeOverlay = null;
    chartForm.maximizeKeyHandler = null;
    chartForm.maximizePageHideHandler = null;
}

function setTreeChartMaximizeButtonState(chartForm, maximized) {
    const translationKey = maximized ? "datatables.modal.minimize.js" : "datatables.modal.maximize.js";
    const label = WJ.translate(translationKey);
    chartForm.maximizeIcon.set("svgPath", maximized ? TREE_MINIMIZE_ICON : TREE_MAXIMIZE_ICON);
    chartForm.maximizeButton.setAll({
        ariaLabel: label,
        tooltipText: label
    });
}

function resizeTreeChart(chartForm) {
    if (chartForm.root == null || chartForm.root.isDisposed()) return;

    window.requestAnimationFrame(() => {
        if (chartForm.root.isDisposed()) return;
        chartForm.root.resize();
        setTreeChartInitialView(chartForm);
    });
}

function normalizeTreeChartData(chartData) {
    if (chartData == null) return [];
    if (Array.isArray(chartData)) return chartData;
    return [chartData];
}

function getTreeLayoutSlotCount(nodes, childDataField) {
    if (Array.isArray(nodes) === false) return 0;

    let leafCount = 0;
    const pendingNodes = [...nodes];
    while (pendingNodes.length > 0) {
        const node = pendingNodes.pop();
        const children = node?.[childDataField];
        if (Array.isArray(children) && children.length > 0) {
            children.forEach(child => pendingNodes.push(child));
        } else {
            leafCount++;
        }
    }
    return leafCount;
}

function addTreeChartTrackpadPinchZoom(chart) {
    let targetZoomLevel = null;

    chart.events.on("wheel", event => {
        const wheelEvent = event.originalEvent;
        if ((wheelEvent.ctrlKey !== true && wheelEvent.metaKey !== true) || wheelEvent.deltaY === 0) return;

        wheelEvent.preventDefault();
        const currentZoomLevel = chart.contents.get("scale", 1);
        const baseZoomLevel = targetZoomLevel ?? currentZoomLevel;
        const normalizedDelta = Math.max(-TREE_PINCH_ZOOM_DELTA, Math.min(TREE_PINCH_ZOOM_DELTA, wheelEvent.deltaY));
        const zoomFactor = Math.pow(2, -normalizedDelta / TREE_PINCH_ZOOM_DELTA);
        targetZoomLevel = Math.max(
            chart.get("minZoomLevel", 1),
            Math.min(chart.get("maxZoomLevel", 32), baseZoomLevel * zoomFactor)
        );

        const expectedZoomLevel = targetZoomLevel;
        const animation = chart.zoomToPoint(chart.toLocal(event.point), targetZoomLevel);
        if (animation == null || animation.stopped) {
            if (targetZoomLevel === expectedZoomLevel) targetZoomLevel = null;
        } else {
            animation.events.once("stopped", () => {
                if (targetZoomLevel === expectedZoomLevel) targetZoomLevel = null;
            });
        }
    });
}

function updateCompactTreeScale(chartForm) {
    const scale = chartForm.chart.contents.get("scale", 1);
    const inverseScale = 1 / scale;

    chartForm.series.circles.each(circle => circle.set("radius", 8 * inverseScale));
    chartForm.series.outerCircles.each(circle => circle.set("radius", 8 * inverseScale));
    chartForm.series.labels.each(label => {
        let y = 0;
        const dataItem = label.dataItem;
        if (dataItem?.get("depth") === chartForm.topDepth) {
            const siblings = dataItem.get("parent")?.get("children") || [];
            if (siblings.length > 1) {
                y = (siblings.indexOf(dataItem) % 2 === 0 ? -8 : 8) * inverseScale;
            }
        }

        label.setAll({
            fontSize: 12 * inverseScale,
            x: 12 * inverseScale,
            y: y,
            maxWidth: 150 * inverseScale,
            maxHeight: 18 * inverseScale
        });
    });
    chartForm.series.links.each(link => link.set("strokeWidth", 1.25 * inverseScale));
}
