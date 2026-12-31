function clickDate(I, year, month, day) {
    const formattedMonth = month.toString().padStart(2, '0');
    const formattedDay = day.toString().padStart(2, '0');

    I.click(locate('div').withAttr({ 'data-vc-date': `${year}-${formattedMonth}-${formattedDay}` }));
    I.waitForElement(locate(locate('div').withAttr({ 'data-vc-date': `${year}-${formattedMonth}-${formattedDay}`})).find('button').withAttr({'aria-selected':'true'}));
}

function waitForCalendarUpdate(I) {
    // The calendar already shows the new dates while the occupancy request can still redraw it and close the picker.
    I.waitForFunction(() => window.jQuery.active === 0, [], 20);
}

/**
 * Select a month in the day booking calendar.
 * @param {CodeceptJS.I} I
 * @param {number} year
 * @param {number} month - starts from 1
 */
async function setDate(I, year, month) {
    waitForCalendarUpdate(I);
    I.clickCss("button.vc-year");
    I.waitForVisible(".vc-years");

    const yearSelector = `button[data-vc-years-year='${year}']`;

    // The occupancy refresh closes the year picker. Advance through the available years and reopen it.
    for (let i = 0; i < 12 && !await I.grabNumberOfVisibleElements(yearSelector); i++) {
        I.click(locate('button[data-vc-years-year]').last());
        waitForCalendarUpdate(I);
        I.clickCss("button.vc-year");
        I.waitForVisible(".vc-years");
    }
    I.waitForVisible(yearSelector, 5);
    I.clickCss(yearSelector);
    waitForCalendarUpdate(I);
    I.clickCss("button.vc-month");
    I.waitForVisible("button.vc-months__month[data-vc-months-month='" + (month - 1) + "']");
    I.clickCss("button.vc-months__month[data-vc-months-month='" + (month - 1) + "']");
    I.waitForInvisible("button.vc-months__month[data-vc-months-month='" + (month - 1) + "']");
    waitForCalendarUpdate(I);

    const monthId = month < 10 ? "0" + month : "" + month;
    I.waitForVisible("div.vc-date[data-vc-date='" + year + "-" + monthId + "-01']");
}

module.exports = {
    setDate,
    clickDate,

    verifyReservationPrice(I, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, expectedPrice) {
        // Nastav rezerváciu
        setReservation(I, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo);

        //Click to another field so change is triggered
        I.clickCss("#DTE_Field_purpose");
        I.waitForValue("#DTE_Field_price", expectedPrice, 10);
    },

    setReservation(I, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, infoMsg = null) {
        setReservation(I, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, infoMsg);
    },

    setWholeDayReservation(I, DTE, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, purpose) {
        setWholeDayReservation(I, DTE, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, purpose);
    },

    changeReservationStatus(I, DT, DTE, buttonSelector, toastTitle, toastMessage, expectedStatus){
        changeReservationStatus(I, DT, DTE, buttonSelector, toastTitle, toastMessage, expectedStatus);
    },

    async deleteReservationObject(I, DT, reservationObjectName) {
        I.amOnPage("/apps/reservation/admin/reservation-objects/");
        DT.filterContains("name", reservationObjectName);
        let rows = await I.getTotalRows();
        if (rows > 0) {
            I.clickCss("td.dt-select-td.sorting_1");
            I.click(DT.btn.delete_button);
            I.waitForElement("div.DTE_Action_Remove");
            I.click("Zmazať", "div.DTE_Action_Remove");
            I.see("Nenašli sa žiadne vyhovujúce záznamy");
        }
    },

    setDiscount(I, DT, DTE, discount) {
        I.amOnPage("/admin/v9/users/user-groups/");
        DT.waitForLoader();
        DT.filterId("id", 1273);
        I.click("ReservationDiscount");
        DTE.waitForEditor('userGroupsDataTable');

        I.fillField("#DTE_Field_priceDiscount", discount);
        DTE.save();
    },

    async deleteReservation(I, DT, DTE, name, value){
        I.amOnPage('/apps/reservation/admin/');
        DT.waitForLoader();
        DT.filterEquals(name, value);
        let rows = await I.getTotalRows();
        if (rows > 0) {
            I.clickCss('.buttons-select-all');
            I.clickCss("button.custom-buttons-remove");
            DTE.waitForModal('reservationDataTable_modal > div > div');
            DTE.save();
        }
        I.see('Nenašli sa žiadne vyhovujúce záznamy');
    },

    generateReservationDatesAndTimes() {
        const year = 2033;
        const startDate = new Date(year, Math.random() * 11, Math.random() * 25);
        const randomDays = Math.floor(Math.random() * 3) + 1;
        const endDate = new Date(startDate);
        endDate.setDate(startDate.getDate() + randomDays);

        const formatDate = (date) =>
          date
            .toISOString()
            .split("T")[0]
            .split("-")
            .reverse()
            .join(".");

        const randomHour = Math.floor(Math.random() * (4 + 1)) + 8;
        const randomStartTime = `${randomHour}:00`;
        const randomEndTime = `${randomHour + Math.floor(Math.random() * 4) + 1}:00`;

        return {
          startDate: formatDate(startDate),
          endDate: formatDate(endDate),
          startTime: randomStartTime,
          endTime: randomEndTime,
        };
      }
}

function setReservation(I, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, infoMsg) {
    //Select our reservation object
    if(reservationObjectName !== null) {
        I.clickCss("#panel-body-dt-reservationDataTable-basic > div.DTE_Field.form-group.row.DTE_Field_Type_select.DTE_Field_Name_reservationObjectId > div.col-sm-7 > div.DTE_Field_InputControl > div > button");
        I.fillField("body > div.bs-container.dropdown.bootstrap-select.form-select > div > div.bs-searchbox > input", reservationObjectName);
        I.wait(1);
        I.pressKey('Enter');
        //I.clickCss("#DTE_Field_purpose"); //Click to hide dropdown with options (fasten test)
    }

    //Set reservation date
    setReservationFields(I, "#DTE_Field_dateFrom", dateFrom, "#DTE_Field_dateTo", dateTo);

    //Set reservation time
    setReservationFields(I, "#DTE_Field_editorFields-reservationTimeFrom", timeFrom, "#DTE_Field_editorFields-reservationTimeTo", timeTo);

    //FIX - need to take focus from dateTo field
    I.clickCss("#DTE_Field_purpose");

    //returns infoMsg if necessary
    if (infoMsg != null) {
        I.seeElement("#DTE_Field_editorFields-infoLabel");
        I.waitForValue("#DTE_Field_editorFields-infoLabel", infoMsg, 10);
    }
}

function setWholeDayReservation(I, DTE, reservationObjectName, dateFrom, dateTo, timeFrom, timeTo, purpose) {
    DTE.waitForEditor("reservationDataTable");
    I.seeInField("#DTE_Field_editorFields-infoLabel", "Zadané časy nie sú platné");
    DTE.selectOption("reservationObjectId", reservationObjectName);
    DTE.fillField("dateFrom", dateFrom);
    DTE.fillField("dateTo", dateTo);
    DTE.fillField("editorFields-arrivingTime", timeFrom);
    DTE.fillField("editorFields-departureTime", timeTo);
    I.pressKey("Enter");
    DTE.clickSwitch("purpose");
    DTE.fillField("purpose", purpose);
}

function setReservationFields(I, fromSelector, fromValue, toSelector, toValue) {
    I.clickCss(fromSelector);
    I.fillField(fromSelector, fromValue);
    I.pressKey('Enter');

    I.clickCss(toSelector);
    I.fillField(toSelector, toValue);
    I.pressKey('Enter');
}

function changeReservationStatus(I, DT, DTE, buttonSelector, toastTitle, toastMessage, expectedStatus) {
    I.click(DT.btn.reservation_edit_button);
    DTE.waitForEditor("reservationDataTable");
    I.clickCss("#pills-dt-reservationDataTable-acceptation-tab");
    I.click(buttonSelector);
    toastHandle(I, toastTitle, toastMessage, true, false);
    I.clickCss("button.toast-close-button");
    DTE.save("reservationDataTable");
    DT.checkTableCell("reservationDataTable", 1, 11, expectedStatus);
}

function toastHandle(I, title, message, approve, shouldWait = true) {
    I.waitForElement("#toast-container-webjet", 10);
    I.waitForText(title, 10, ".toast-title");
    I.waitForText(message, 10, ".toastr-message");
    if (approve)
      I.click(locate("#toast-container-webjet").find(".toastr-buttons button.btn-primary").withText("Potvrdiť"));
    else
      I.click(locate("#toast-container-webjet").find("button.toast-close-button"));
    if (shouldWait)
      I.waitForInvisible("#toast-container-webjet", 10);
}
